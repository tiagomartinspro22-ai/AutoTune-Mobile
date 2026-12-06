package com.autotunemobile.app;
/** Creative starting points, not artist-approved or exact studio settings.
 * amount, retune ms, humanize, flex, vibrato, classic, comp, room, echo, tone.
 * Keep song key independent of the preset.
 */
public final class VocalPresets {
 private VocalPresets(){}
 public static final String[] NAMES={"Natural — Transparent","Melodic — Modern","Hard Tune — Classic","PNL inspire — Atmosphere","Jul inspire — Bright melodic","Damso inspire — Dark close","Ninho inspire — Melodic clean","SCH inspire — Dark space","Travis Scott inspire — Wide echo","The Weeknd inspire — Smooth pop","YUZMV inspire — Intime & mélancolique"};
 public static final int[] DUCK={0,0,0,35,35,35,35,35,35,35,48};
 public static final int[] WARMTH={0,0,0,12,12,22,12,22,12,12,24};
 public static final int[][] VALUES={
  {85,35,35,10,100,0,0,0,0,0},
  {100,12,10,0,65,0,0,0,0,0},
  {100,0,0,0,0,1,0,0,0,0},
  {100,7,8,0,40,0,48,68,42,-8},
  {100,2,0,0,12,1,62,20,12,42},
  {90,24,30,8,85,0,42,12,8,-35},
  {100,9,12,0,45,0,55,24,22,18},
  {92,17,20,5,70,0,53,43,23,-42},
  {100,4,4,0,20,1,60,55,64,15},
  {92,26,32,8,90,0,48,38,16,30},
  {96,16,23,5,80,0,46,52,24,-12}
 };
}
