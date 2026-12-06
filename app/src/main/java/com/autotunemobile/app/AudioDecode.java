package com.autotunemobile.app;
import android.media.*;
import java.io.*;
import java.nio.*;
/** Convert supported compressed instrumentals to a temporary integer PCM WAV. */
final class AudioDecode {
 static void decode(File src,File dst)throws Exception{
  MediaExtractor ex=new MediaExtractor();MediaCodec codec=null;boolean ok=false;
  try{ex.setDataSource(src.getAbsolutePath());MediaFormat fmt=null;for(int i=0;i<ex.getTrackCount();i++){MediaFormat f=ex.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);if(mime!=null&&mime.startsWith("audio/")){ex.selectTrack(i);fmt=f;break;}}if(fmt==null)throw new IOException("Aucune piste audio");
   codec=MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME));codec.configure(fmt,null,null,0);codec.start();
   boolean inputEnded=false,outputEnded=false;int rate=fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE),ch=fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT),enc=AudioFormat.ENCODING_PCM_16BIT;long bytes=0;
   MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();long deadline=System.nanoTime()+300_000_000_000L;
   try(RandomAccessFile out=new RandomAccessFile(dst,"rw")){out.setLength(0);out.write(new byte[44]);while(!outputEnded){if(Thread.currentThread().isInterrupted()||System.nanoTime()>deadline)throw new IOException("Décodage interrompu");
    if(!inputEnded){int ix=codec.dequeueInputBuffer(10000);if(ix>=0){ByteBuffer in=codec.getInputBuffer(ix);if(in==null)throw new IOException("Buffer codec");in.clear();int n=ex.readSampleData(in,0);if(n<0){codec.queueInputBuffer(ix,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnded=true;}else{codec.queueInputBuffer(ix,0,n,ex.getSampleTime(),0);ex.advance();}}}
    int ox=codec.dequeueOutputBuffer(info,10000);if(ox==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat o=codec.getOutputFormat();int nr=o.getInteger(MediaFormat.KEY_SAMPLE_RATE),nc=o.getInteger(MediaFormat.KEY_CHANNEL_COUNT),ne=o.containsKey(MediaFormat.KEY_PCM_ENCODING)?o.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;if(bytes>0&&(nr!=rate||nc!=ch||ne!=enc))throw new IOException("Format change pendant décodage");rate=nr;ch=nc;enc=ne;}
    else if(ox>=0){ByteBuffer buf=codec.getOutputBuffer(ox);if(buf!=null&&info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){if(ch<1||ch>2||rate<8000||rate>192000||(enc!=AudioFormat.ENCODING_PCM_16BIT&&enc!=AudioFormat.ENCODING_PCM_FLOAT))throw new IOException("Format audio non pris en charge");buf.position(info.offset);buf.limit(info.offset+info.size);buf.order(ByteOrder.LITTLE_ENDIAN);int width=enc==AudioFormat.ENCODING_PCM_FLOAT?4:2;if(buf.remaining()%(width*ch)!=0)throw new IOException("PCM incomplet");byte[] block=new byte[(buf.remaining()/width)*2];for(int i=0;i<block.length;i+=2){int sample;if(width==4){float v=buf.getFloat();sample=Float.isFinite(v)?Math.round(Math.max(-1,Math.min(1,v))*32767):0;}else sample=buf.getShort();block[i]=(byte)sample;block[i+1]=(byte)(sample>>8);}bytes+=block.length;if(bytes>512L*1024*1024)throw new IOException("Audio décodé trop volumineux");out.write(block);}
     outputEnded=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;codec.releaseOutputBuffer(ox,false);}
   }
   if(bytes==0)throw new IOException("Audio vide");out.seek(0);out.writeBytes("RIFF");out.writeInt(Integer.reverseBytes((int)(36+bytes)));out.writeBytes("WAVEfmt ");out.writeInt(Integer.reverseBytes(16));out.writeShort(Short.reverseBytes((short)1));out.writeShort(Short.reverseBytes((short)ch));out.writeInt(Integer.reverseBytes(rate));out.writeInt(Integer.reverseBytes(rate*ch*2));out.writeShort(Short.reverseBytes((short)(ch*2)));out.writeShort(Short.reverseBytes((short)16));out.writeBytes("data");out.writeInt(Integer.reverseBytes((int)bytes));}
   WavImport.validate(dst);ok=true;
  }finally{if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}ex.release();if(!ok)dst.delete();}
 }
}
