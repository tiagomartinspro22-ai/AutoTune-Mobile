package com.autotunemobile.app;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import java.nio.*;
import java.util.concurrent.CancellationException;

/** Decode only audio from an explicitly selected file. No network or playback capture. */
public final class InstrumentalAnalyzer {
 private InstrumentalAnalyzer(){}
 public static KeyEstimator.Result analyze(Context context,Uri uri) throws Exception {
  MediaExtractor extractor=new MediaExtractor();MediaCodec codec=null;
  try {
   extractor.setDataSource(context,uri,null);
   MediaFormat format=null;
   for(int i=0;i<extractor.getTrackCount();i++){MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){extractor.selectTrack(i);format=f;break;}}
   if(format==null)throw new IllegalArgumentException("Aucune piste audio");
   int rate=format.getInteger(MediaFormat.KEY_SAMPLE_RATE),channels=format.getInteger(MediaFormat.KEY_CHANNEL_COUNT),encoding=AudioFormat.ENCODING_PCM_16BIT;
   KeyEstimator estimator=new KeyEstimator(rate);
   codec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));codec.configure(format,null,null,0);codec.start();
   boolean inputEnded=false,outputEnded=false;long deadline=System.nanoTime()+120_000_000_000L;
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
   while(!outputEnded&&!estimator.full()){
    if(Thread.currentThread().isInterrupted())throw new CancellationException();
    if(System.nanoTime()>deadline)throw new IllegalStateException("Analyse trop longue");
    if(!inputEnded){int ix=codec.dequeueInputBuffer(10000);if(ix>=0){ByteBuffer b=codec.getInputBuffer(ix);if(b==null)throw new IllegalStateException("Tampon decodeur absent");b.clear();int n=extractor.readSampleData(b,0);if(n<0){codec.queueInputBuffer(ix,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnded=true;}else{codec.queueInputBuffer(ix,0,n,extractor.getSampleTime(),0);extractor.advance();}}}
    int ox=codec.dequeueOutputBuffer(info,10000);
    if(ox==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat out=codec.getOutputFormat();int sr=out.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=out.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=out.containsKey(MediaFormat.KEY_PCM_ENCODING)?out.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;if(sr!=rate){rate=sr;estimator=new KeyEstimator(rate);}}
    else if(ox>=0){
     ByteBuffer b=codec.getOutputBuffer(ox);
     if(b!=null&&info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){b.position(info.offset);b.limit(info.offset+info.size);b.order(ByteOrder.LITTLE_ENDIAN);
      if(encoding!=AudioFormat.ENCODING_PCM_16BIT&&encoding!=AudioFormat.ENCODING_PCM_FLOAT)throw new IllegalArgumentException("Format PCM non pris en charge");
      int bytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;
      if(channels<1||channels>32)throw new IllegalArgumentException("Nombre de canaux invalide");
      while(b.remaining()>=bytes*channels&&!estimator.full()){float x=0;for(int c=0;c<channels;c++)x+=bytes==4?b.getFloat():b.getShort()/32768f;estimator.push(x/channels);}
     }
     outputEnded=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(ox,false);
    }
   }
   return estimator.result();
  }finally{if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}extractor.release();}
 }
}
