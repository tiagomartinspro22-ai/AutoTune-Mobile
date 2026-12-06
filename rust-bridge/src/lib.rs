use skato_core::{EngineConfig, EngineKind, LatencyMode, PitchFrame, QualityTier, ScaleKind, Settings, VoiceRange, cents_to_hz};
use skato_engine::Engine;
use rtrb::Consumer;

#[repr(C)]
#[derive(Clone,Copy)]
pub struct Telemetry { hz:f32, target_midi:f32, cents_error:f32, confidence:f32, output_midi:f32 }
fn empty()->Telemetry {Telemetry{hz:0.0,target_midi:-1.0,cents_error:0.0,confidence:0.0,output_midi:-1.0}}
pub struct MobileEngine { engine:Engine, rx:Option<Consumer<PitchFrame>>, settings:Settings, enabled:bool, fade:usize, latest:Telemetry }

#[unsafe(no_mangle)]
pub extern "C" fn skato_create(rate:u32)->*mut MobileEngine {
    if !(44100..=192000).contains(&rate) {return std::ptr::null_mut();}
    let mut engine=Engine::new(EngineConfig{sample_rate:rate as f32,channels:1,max_block:4096,latency_mode:LatencyMode::Live,voice_range:VoiceRange::AltoTenor,..EngineConfig::default()});
    let settings=Settings{engine:EngineKind::Natural,tier:QualityTier::Hq,humanize:35.0,flex_tune:10.0,preserve_vibrato:true,ignore_vibrato:true,retune_ms:35.0,amount:0.85,snap_min_cents:3.0,..Settings::default()};
    engine.set_settings(&settings);
    let rx=engine.take_telemetry();engine.set_telemetry_enabled(true);
    Box::into_raw(Box::new(MobileEngine{engine,rx,settings,enabled:false,fade:0,latest:empty()}))
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_destroy(p:*mut MobileEngine){if !p.is_null(){drop(unsafe{Box::from_raw(p)});}}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_latency(p:*const MobileEngine)->u32{unsafe{p.as_ref()}.map_or(0,|p|p.engine.latency_samples())}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn skato_process(p:*mut MobileEngine,data:*mut f32,n:usize,enabled:i32,key:i32,mode:i32,amount:f32,speed:f32,humanize:f32,flex:f32,vibrato:f32,classic:i32,telemetry:*mut Telemetry){
    let Some(p)=(unsafe{p.as_mut()})else{return};
    if data.is_null()||n==0||n>8192{return}
    let buf=unsafe{std::slice::from_raw_parts_mut(data,n)};
    if enabled==0||amount<=0.0{p.enabled=false;p.latest=empty();if let Some(t)=unsafe{telemetry.as_mut()}{*t=p.latest;}return}
    if !p.enabled{
        p.engine.reset();
        if let Some(rx)=p.rx.as_mut(){while rx.pop().is_ok(){}}
        p.enabled=true;p.fade=0;p.latest=empty();
    }
    let mut s=p.settings;
    s.key=key.clamp(0,11) as u8;
    s.scale=match mode{1=>ScaleKind::Major,2=>ScaleKind::NaturalMinor,_=>ScaleKind::Chromatic};
    s.note_states=s.scale.note_states(s.key);
    s.amount=amount.clamp(0.0,1.0);s.retune_ms=speed.clamp(0.0,200.0);
    s.humanize=humanize.clamp(0.0,100.0);s.flex_tune=flex.clamp(0.0,100.0);s.vibrato_depth=vibrato.clamp(0.0,1.0);
    s.preserve_vibrato=vibrato>0.0;s.ignore_vibrato=vibrato>0.0;
    s.engine=if classic!=0{EngineKind::Classic}else{EngineKind::Natural};s.snap_min_cents=0.0;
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
