use skato_core::{EngineConfig, EngineKind, LatencyMode, PitchFrame, QualityTier, ScaleKind, Settings, VoiceRange, cents_to_hz};
use skato_engine::Engine;
use rtrb::Consumer;

#[repr(C)]
#[derive(Clone,Copy)]
pub struct Telemetry { hz:f32, target_midi:f32, cents_error:f32, confidence:f32, output_midi:f32 }
fn empty()->Telemetry {Telemetry{hz:0.0,target_midi:-1.0,cents_error:0.0,confidence:0.0,output_midi:-1.0}}
pub struct MobileEngine { steady:bool, high:bool, silent:usize, engine:Engine, rx:Option<Consumer<PitchFrame>>, settings:Settings, enabled:bool, fade:usize, latest:Telemetry, tier:QualityTier, formant:f32, transition:Option<f32>, tracking:f32 }

#[unsafe(no_mangle)]
pub extern "C" fn skato_create(rate:u32)->*mut MobileEngine {skato_create_configured(rate,0,4)}
#[unsafe(no_mangle)]
pub extern "C" fn skato_create_configured(rate:u32,latency:i32,range:i32)->*mut MobileEngine {
    if !(44100..=192000).contains(&rate) {return std::ptr::null_mut();}
    let mut engine=Engine::new(EngineConfig{sample_rate:rate as f32,channels:1,max_block:4096,latency_mode:match latency{1=>LatencyMode::LivePlus,2=>LatencyMode::Studio,_=>LatencyMode::Live},voice_range:match range{0=>VoiceRange::LowMale,2=>VoiceRange::Soprano,3|4=>VoiceRange::Wide,_=>VoiceRange::AltoTenor},..EngineConfig::default()});
    let settings=Settings{engine:EngineKind::Natural,tier:QualityTier::Hq,humanize:35.0,flex_tune:10.0,preserve_vibrato:true,ignore_vibrato:true,retune_ms:35.0,amount:0.85,snap_min_cents:3.0,..Settings::default()};
    engine.set_settings(&settings);
    let rx=engine.take_telemetry();engine.set_telemetry_enabled(true);
    Box::into_raw(Box::new(MobileEngine{steady:range==4,high:false,silent:0,engine,rx,settings,enabled:false,fade:0,latest:empty(),tier:QualityTier::Hq,formant:0.0,transition:None,tracking:50.0}))
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_destroy(p:*mut MobileEngine){if !p.is_null(){drop(unsafe{Box::from_raw(p)});}}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_latency(p:*const MobileEngine)->u32{unsafe{p.as_ref()}.map_or(0,|p|p.engine.latency_samples())}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_advanced(p:*mut MobileEngine,tier:i32,formant:f32,transition:f32,tracking:f32){
    let Some(p)=(unsafe{p.as_mut()})else{return};
    p.tier=match tier{0=>QualityTier::Eco,2=>QualityTier::Max,_=>QualityTier::Hq};
    p.formant=if formant.is_finite(){formant.clamp(-3.0,3.0)}else{0.0};
    p.transition=if transition.is_finite()&&transition>=0.0{Some(transition.clamp(0.0,200.0))}else{None};
    p.tracking=if tracking.is_finite(){tracking.clamp(0.0,100.0)}else{50.0};
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_process(p:*mut MobileEngine,data:*mut f32,n:usize,enabled:i32,key:i32,mode:i32,amount:f32,speed:f32,humanize:f32,flex:f32,vibrato:f32,classic:i32,telemetry:*mut Telemetry){
    let Some(p)=(unsafe{p.as_mut()})else{return};
    if data.is_null()||n==0||n>8192{return}
    let buf=unsafe{std::slice::from_raw_parts_mut(data,n)};
    if enabled==0||amount<=0.0{p.enabled=false;p.latest=empty();if let Some(t)=unsafe{telemetry.as_mut()}{*t=p.latest;}return}
    if !p.enabled{
        p.engine.reset();
        if let Some(rx)=p.rx.as_mut(){while rx.pop().is_ok(){}}
        p.enabled=true;p.high=false;p.silent=0;p.fade=0;p.latest=empty();
    }
    let mut s=p.settings;
    s.tier=p.tier;s.formant_st=p.formant;s.transition_ms=p.transition;s.tracking=p.tracking;
    s.key=key.clamp(0,11) as u8;
    s.scale=match mode{1=>ScaleKind::Major,2=>ScaleKind::NaturalMinor,_=>ScaleKind::Chromatic};
    s.note_states=s.scale.note_states(s.key);
    s.amount=amount.clamp(0.0,1.0);s.retune_ms=speed.clamp(0.0,200.0);
    s.humanize=humanize.clamp(0.0,100.0);s.flex_tune=flex.clamp(0.0,100.0);s.vibrato_depth=vibrato.clamp(0.0,1.0);
    s.preserve_vibrato=vibrato>0.0;s.ignore_vibrato=vibrato>0.0;
    s.engine=if classic!=0{EngineKind::Classic}else{EngineKind::Natural};s.snap_min_cents=0.0;
    // Wider note hysteresis only in the upper register. A genuine leap still
    // switches immediately. Keep the low voice and explicit legacy modes unchanged.
    if p.steady {
        if p.latest.hz>=650.0 {p.high=true;}
        if p.latest.hz>0.0 {
            p.silent=0;
            if p.latest.hz<540.0 {p.high=false;}
        } else {
            p.silent=p.silent.saturating_add(n);
            if p.silent>(p.engine.config().sample_rate*0.095) as usize {p.high=false;}
        }
        s.tolerance_cents=if p.high{28.0}else{8.0};
        s.tolerance_ms=if p.high{85.0}else{0.0};
        s.ignore_vibrato=p.high||vibrato>0.0;
    }
    if s!=p.settings{p.engine.set_settings(&s);p.settings=s;}
    for block in buf.chunks_mut(4096){p.engine.process(&mut[block],&[]);}
    let fade_len=(p.engine.config().sample_rate*0.008) as usize;
    for x in buf.iter_mut(){if p.fade<fade_len{*x*=p.fade as f32/fade_len.max(1) as f32;p.fade+=1;}}
    if let Some(rx)=p.rx.as_mut(){while let Ok(f)=rx.pop(){p.latest=if f.detected>0.0&&f.target>0.0{Telemetry{hz:cents_to_hz(f.detected),target_midi:f.target/100.0,cents_error:f.target-f.detected,confidence:f.confidence,output_midi:if f.output>0.0{f.output/100.0}else{-1.0}}}else{empty()};}}
    if let Some(t)=unsafe{telemetry.as_mut()}{*t=p.latest;}
}
#[cfg(test)]
mod tests{
    use super::*;
    #[test]fn dry_exact_and_live_finite(){
        let p=skato_create(48000);assert!(!p.is_null());
        let mut frame=empty();let mut x=[0.1f32;128];
        unsafe{
            skato_process(p,x.as_mut_ptr(),x.len(),0,0,0,1.0,20.0,0.0,0.0,1.0,0,&mut frame);assert_eq!(x,[0.1;128]);
            assert!(skato_latency(p)>0);let mut phase=0f32;
            for _ in 0..400{
                for s in &mut x{*s=0.25*phase.sin();phase+=std::f32::consts::TAU*225.0/48000.0;}
                skato_process(p,x.as_mut_ptr(),x.len(),1,0,0,0.85,35.0,35.0,10.0,1.0,0,&mut frame);
                assert!(x.iter().all(|v|v.is_finite()));
            }
            assert!(frame.hz>200.0&&frame.hz<250.0,"detected {}",frame.hz);
            assert!((frame.target_midi-57.0).abs()<0.1,"target {}",frame.target_midi);
            skato_destroy(p);
        }
    }
    #[test]fn max_quality_modes_and_controls(){
        for latency in [0,1,2]{
            let p=skato_create_configured(48000,latency,1);assert!(!p.is_null());
            let mut frame=empty();let mut x=[0.0f32;128];let mut last=0.0;let mut crossings=0;let mut sample=0usize;
            unsafe{
                skato_advanced(p,2,0.0,-1.0,50.0);
                assert!(skato_latency(p)>0);
                for block in 0..750{
                    for v in &mut x{*v=0.25*(std::f64::consts::TAU*229.0*sample as f64/48000.0).sin() as f32;sample+=1;}
                    skato_process(p,x.as_mut_ptr(),x.len(),1,0,1,1.0,0.0,0.0,0.0,0.0,0,&mut frame);
                    for &v in &x{assert!(v.is_finite());if block>=375&&last<=0.0&&v>0.0{crossings+=1;}last=v;}
                }
                assert_eq!((*p).settings.tier,QualityTier::Max);
                assert!((crossings as i32-220).abs()<=5,"mode {latency}, measured {crossings}");
                skato_advanced(p,2,1.5,35.0,65.0);
                skato_process(p,x.as_mut_ptr(),x.len(),1,0,1,1.0,20.0,10.0,0.0,1.0,0,&mut frame);
                assert_eq!((*p).settings.formant_st,1.5);assert_eq!((*p).settings.transition_ms,Some(35.0));assert_eq!((*p).settings.tracking,65.0);
                assert!(x.iter().all(|v|v.is_finite()));skato_destroy(p);
            }
        }
        for range in 0..4{let p=skato_create_configured(44100,0,range);assert!(!p.is_null());unsafe{skato_destroy(p);}}
    }
    #[test]fn measured_waveform_moves_toward_target(){
        for classic in [0,1] {
            let p=skato_create(48000);assert!(!p.is_null());
            let mut frame=empty();let mut x=[0.0f32;128];
            let mut last=0.0;let mut crossings=0;let mut sample=0usize;
            unsafe {
                for block in 0..750 {
                    for s in &mut x {*s=0.25*(std::f64::consts::TAU*229.0*sample as f64/48000.0).sin() as f32;sample+=1;}
                    skato_process(p,x.as_mut_ptr(),x.len(),1,0,1,1.0,0.0,0.0,0.0,0.0,classic,&mut frame);
                    for &s in &x{assert!(s.is_finite());if block>=375&&last<=0.0&&s>0.0{crossings+=1;}last=s;}
                }
                println!("engine={classic}, measured output rising crossings per second={crossings}",);
                assert!((frame.target_midi-57.0).abs()<0.1);
                assert!((crossings as i32-220).abs()<=5,"measured {crossings}, input 229 Hz, target 220 Hz");
                skato_destroy(p);
            }
        }
    }
}

#[cfg(test)]
mod register_tests {
    use super::*;
    // Run the exported Android ABI, measuring both the tracker's Hz and the corrected waveform.
    fn trial(range:i32, rate:u32, freq:f64, vibrato:bool, classic:i32)->(f32,f32,f32,usize) {
        let p=skato_create_configured(rate,0,range);
        assert!(!p.is_null());
        let mut frame=empty();
        let mut phase=0.0_f64;
        let mut buf=[0.0_f32;192];
        let mut ok=0;let mut total=0;let mut octave=0;
        let mut crossings=0;let mut n=0;let mut last=0.0;
        let mut hz=0.0;let mut switches=0;let mut prev=-1.0;
        unsafe {
            skato_advanced(p,2,0.0,-1.0,56.0);
            for b in 0..(rate as usize/192) {
                for (i,s) in buf.iter_mut().enumerate() {
                    let t=(b*192+i) as f64/rate as f64;
                    hz=freq*if vibrato{1.0+0.017*(std::f64::consts::TAU*5.2*t).sin()}else{1.0};
                    phase+=std::f64::consts::TAU*hz/rate as f64;
                    let voice=phase.sin()+0.22*(phase*2.0).sin()+0.085*(phase*3.0).sin();
                    *s=(0.23*voice*(t*80.0).min(1.0)) as f32;
                }
                skato_process(p,buf.as_mut_ptr(),buf.len(),1,0,0,1.0,5.0,0.0,0.0,0.0,classic,&mut frame);
                for &s in &buf {
                    assert!(s.is_finite());
                    if b*192>rate as usize/4 {
                        if s>0.0 && last<=0.0 {crossings+=1;}
                        n+=1;
                    }
                    last=s;
                }
                if b*192>rate as usize/4 {
                    total+=1;
                    if frame.target_midi>=0.0 {
                        if prev>=0.0&&(frame.target_midi-prev).abs()>0.5 {switches+=1;}
                        prev=frame.target_midi;
                    }
                    let ratio=frame.hz/hz as f32;
                    if (ratio-1.0).abs()<0.04 {ok+=1;}
                    if (0.44..0.56).contains(&ratio){octave+=1;}
                }
            }
            skato_destroy(p);
        }
        let score=ok as f32/total as f32;
        let folds=octave as f32/total as f32;
        let actual=crossings as f32*rate as f32/n as f32;
        println!("pitch-check range={range} rate={rate} input={freq} vib={vibrato} classic={classic} tracked={score:.3} folded={folds:.3} output={actual:.1} switches={switches}");
        (score,folds,actual,switches)
    }
    #[test]fn tracks_high_notes_without_folding(){
        for rate in [44100,48000,88200,96000]{
            for freq in [895.0,1011.0,1090.0,1255.0,1365.0]{
                let (tracked,folds,output,_) = trial(4,rate,freq,false,0);
                assert!(tracked>0.94&&folds<0.015,"rate={rate} freq={freq}");
                let target=440.0*2.0_f64.powf((12.0*(freq/440.0).log2()).round()/12.0);
                assert!(((output as f64/target)-1.0).abs()<0.013,"measured {output} vs {target}");
            }
            let (tracked,folds,_,_)=trial(4,rate,1011.0,true,0);
            assert!(tracked>0.94&&folds<0.02);
        }
        let plain=trial(3,48000,1011.0,true,0);
        let steady=trial(4,48000,1011.0,true,0);
        assert!(steady.3<=plain.3,"extra target switches");
        assert!(trial(4,48000,1011.0,false,1).0>0.94);
        assert!(trial(4,48000,107.0,false,0).0>0.94);
    }
}
