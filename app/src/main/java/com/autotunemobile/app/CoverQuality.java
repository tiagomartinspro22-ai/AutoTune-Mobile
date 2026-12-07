package com.autotunemobile.app;
import java.io.*;
/** Detect silence or a near-identical copy, not a proof of vocal removal. */
final class CoverQuality {
 static final class Result {
  final double originalRms,backingRms,relativeDifference;
  Result(double a,double b,double d){originalRms=a;backingRms=b;relativeDifference=d;}
  boolean silent(){return backingRms<.0001||backingRms<originalRms*.002;}
  boolean copy(){return relativeDifference<.01;}
  String report(){return String.format(java.util.Locale.FRANCE,"Original : %.1f dBFS\nInstrumentale : %.1f dBFS\nDifférence audio (hors volume) : %.1f %%",VocalEngineer.db(originalRms),VocalEngineer.db(backingRms),100*relativeDifference);}
 }
 static Result inspect(File original,File backing)throws IOException{
  VocalEngineer.Format a=VocalEngineer.format(original),b=VocalEngineer.format(backing);
  if(a.rate!=b.rate||a.ch!=b.ch||a.frames()!=b.frames())throw new IOException("Les pistes ne sont pas synchronisées");
  double aa=0,bb=0,ab=0;long count=a.frames()*a.ch;
  try(InputStream x=VocalEngineer.audio(original,a);InputStream y=VocalEngineer.audio(backing,b)){for(long i=0;i<count;i++){if((i&65535)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();double u=VocalEngineer.sample(x,a.bits),v=VocalEngineer.sample(y,b.bits);aa+=u*u;bb+=v*v;ab+=u*v;}}
  double corr=aa>0&&bb>0?ab/Math.sqrt(aa*bb):0;return new Result(Math.sqrt(aa/count),Math.sqrt(bb/count),Math.sqrt(Math.max(0,1-Math.max(0,corr)*Math.max(0,corr))));
 }
 static Result requireDistinct(File original,File backing)throws IOException{
  Result r=inspect(original,backing);
  if(r.silent())throw new IOException("La piste instrumentale est presque silencieuse. Aucun résultat publié.");
  if(r.copy())throw new IOException("L’IA n’a produit aucune séparation mesurable (piste presque identique). Essaie le modèle renforcé ou un autre morceau.");
  return r;
 }
}
