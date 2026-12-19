package com.autotunemobile.app;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.*;
/** Native UI primitives, with large touch targets and no web dependencies. */
final class StudioUi {
 static final int BG=0xff0c0c11, PANEL=0xff18181f, LINE=0xff30303c, FG=0xfff7f6fc,
     MUTED=0xffacaaba, ACC=0xffc1a6ff, MINT=0xff70e5c4, REC=0xffff536f, GOLD=0xffffc686;
 static final int[] TRACK={ACC,MINT,0xffff94b3,GOLD,0xff85baff,0xffcc98f8};
 static int track(int n){return TRACK[Math.floorMod(n,TRACK.length)];}
 static LinearLayout column(Context c){LinearLayout v=new LinearLayout(c);v.setOrientation(LinearLayout.VERTICAL);return v;}
 static TextView heading(Context c,String name,int size){
  TextView t=label(c,name,size,FG);t.setTypeface(Typeface.DEFAULT_BOLD);t.setLetterSpacing(-.023f);return t;
 }
 static TextView caption(Context c,String name){
  TextView t=label(c,name,11,MUTED);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  t.setLetterSpacing(.105f);return t;
 }
 static void section(LinearLayout panel,String name){
  Context c=panel.getContext();TextView tag=caption(c,name);
  tag.setPadding(dp(c,4),dp(c,16),0,dp(c,8));panel.addView(tag);
 }
 static void ellipsis(TextView t){t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);}
 static void line(LinearLayout l){
  View rule=new View(l.getContext());rule.setBackgroundColor(LINE);
  l.addView(rule,new LinearLayout.LayoutParams(-1,Math.max(1,dp(l.getContext(),.5f))));
 }
 static void action(LinearLayout l,View button){
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(l.getContext(),6);l.addView(button,lp);
 }
 static Button icon(Context c,int kind,String desc){
  Button b=button(c,"",false);b.setContentDescription(desc);b.setPadding(0,0,0,0);
  b.setCompoundDrawablesWithIntrinsicBounds(new GlyphDrawable(c,kind),null,null,null);
  int pad=dp(c,13.5f);b.setPadding(pad,0,0,0);styleNav(b,false);return b;
 }
 static void iconSlot(LinearLayout l,View b){l.addView(b,new LinearLayout.LayoutParams(dp(l.getContext(),48),dp(l.getContext(),48)));}
 static void editor(EditText field){
  Context c=field.getContext();field.setBackground(bg(c,0xff21212b,LINE,13));field.setTextSize(15);
  field.setTextColor(FG);field.setHintTextColor(MUTED);int p=dp(c,13);field.setPadding(p,p,p,p);
 }
 static int dp(Context c,float d){return (int)(d*c.getResources().getDisplayMetrics().density+.5f);}
 static GradientDrawable bg(Context c,int color,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,radius));if(stroke!=0)g.setStroke(dp(c,1),stroke);return g;}
 static TextView label(Context c,String s,int size,int color){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setLineSpacing(0,1.06f);return t;}
 static LinearLayout panel(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);l.setBackground(bg(c,PANEL,LINE,18));int p=dp(c,12);l.setPadding(p,p,p,p);return l;}
 static void gap(LinearLayout l,int d){View v=new View(l.getContext());l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),d)));}
 static Button button(Context c,String text,boolean primary){Button b=new Button(c);b.setText(text);b.setAllCaps(false);b.setTextColor(primary?0xff171127:FG);b.setTextSize(14);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  b.setMinWidth(0);b.setMinimumWidth(0);b.setElevation(0);b.setStateListAnimator(null);
  b.setPadding(dp(c,10),dp(c,8),dp(c,10),dp(c,8));b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));styleButton(b,primary);return b;}
 static void styleButton(Button b,boolean selected){Context c=b.getContext();b.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled},{}},new int[]{selected?0xff625a71:0xff898795,selected?0xff201531:FG}));b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),bg(c,selected?ACC:0xff24242e,selected?0:LINE,13),null));}
 static void styleNav(Button b,boolean selected){Context c=b.getContext();b.setTextColor(selected?ACC:MUTED);b.setSelected(selected);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22b49aff),bg(c,selected?0xff302740:0x00000000,0,9),bg(c,0xffffffff,0,9)));}
 static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
 static void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(r.getContext(),3),dp(r.getContext(),3),dp(r.getContext(),3),dp(r.getContext(),3));r.addView(v,p);}
 /** Quiet two-line tiles: readable names, subdued backgrounds, separate descriptions. */
 static final class PresetTile extends LinearLayout {
  private final TextView title,subtitle;
  PresetTile(Context c,String name,String description,int icon,boolean centered){
   super(c);setOrientation(VERTICAL);setGravity(centered?android.view.Gravity.CENTER:android.view.Gravity.CENTER_VERTICAL);setPadding(dp(c,12),dp(c,10),dp(c,12),dp(c,10));setMinimumHeight(dp(c,centered?100:80));setClickable(true);setFocusable(true);setContentDescription(name+" · "+description);
   if(icon>=0){LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(c,23),dp(c,23));sp.bottomMargin=dp(c,6);addView(new LineGlyph(c,icon),sp);}
   title=label(c,name,14,FG);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);title.setMaxLines(2);title.setGravity(centered?android.view.Gravity.CENTER:android.view.Gravity.START);addView(title,new LinearLayout.LayoutParams(-1,-2));
   subtitle=label(c,description,11,MUTED);subtitle.setMaxLines(2);subtitle.setGravity(centered?android.view.Gravity.CENTER:android.view.Gravity.START);LinearLayout.LayoutParams sub=new LinearLayout.LayoutParams(-1,-2);sub.topMargin=dp(c,3);addView(subtitle,sub);mark(false);
  }
  void mark(boolean selected){setSelected(selected);setBackground(new RippleDrawable(ColorStateList.valueOf(0x22b49aff),bg(getContext(),selected?0xff292239:0xff1a1923,selected?0xffa68aef:0xff302e3b,14),null));title.setTextColor(selected?0xffe6d9ff:FG);subtitle.setTextColor(selected?0xffcbbbe8:MUTED);}
 }
 static PresetTile tile(Context c,String name,String desc,int icon,boolean centered){return new PresetTile(c,name,desc,icon,centered);}
 static void tileSlot(LinearLayout row,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(row.getContext(),4),dp(row.getContext(),4),dp(row.getContext(),4),dp(row.getContext(),4));row.addView(v,p);}
 /** Compact icon button with a small label and full accessible hit target. */
 static Button compact(Context c,String text,String description,int glyph){
  Button b=button(c,text,false);b.setTextSize(11);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setContentDescription(description);b.setPadding(dp(c,1),dp(c,3),dp(c,1),dp(c,3));b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(c,50));b.setMinimumHeight(dp(c,50));b.setGravity(android.view.Gravity.CENTER);b.setCompoundDrawablesWithIntrinsicBounds(null,new GlyphDrawable(c,glyph),null,null);b.setCompoundDrawablePadding(dp(c,5));styleNav(b,false);return b;
 }
 static final class LineGlyph extends View {
  private final GlyphDrawable glyph;LineGlyph(Context c,int k){super(c);glyph=new GlyphDrawable(c,k);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);glyph.setBounds(0,0,getWidth(),getHeight());glyph.draw(c);}
 }
 static final class GlyphDrawable extends android.graphics.drawable.Drawable{
  private final int kind,size;private final android.graphics.Paint p=new android.graphics.Paint(3);
  GlyphDrawable(Context c,int k){kind=k;size=dp(c,21);}
  private void line(android.graphics.Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
  private void path(android.graphics.Canvas c,float... xy){android.graphics.Path a=new android.graphics.Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
  @Override public void draw(android.graphics.Canvas c){android.graphics.Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);p.setColor(kind>=10?FG:ACC);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
   switch(kind){
    case 30:
     path(c,3,11,3,9,7,5,20,5,17,2);line(c,20,5,17,8);
     path(c,21,11,21,15,17,19,4,19,7,22);line(c,4,19,7,16);break;
    case 0:line(c,12,5,12,19);line(c,5,12,19,12);break;
    case 1:for(int i=0;i<5;i++){int h=i%2==0?4:8;line(c,4+i*4,12-h,4+i*4,12+h);}break;
    case 2:path(c,9,16,9,5,20,3,20,14);line(c,9,9,20,7);c.drawOval(3,14,9,20,p);c.drawOval(14,12,20,18,p);break;
    case 3:path(c,12,3,14,9,21,12,14,15,12,21,10,15,3,12,10,9,12,3);break;
    case 4:for(int i=0;i<3;i++){float y=5+i*7;line(c,3,y,21,y);float x=i==1?15:9;line(c,x,y-3,x,y+3);}break;
    case 5:c.drawCircle(12,12,6,p);c.drawCircle(12,12,2,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;line(c,12+(float)Math.cos(a)*7,12+(float)Math.sin(a)*7,12+(float)Math.cos(a)*10,12+(float)Math.sin(a)*10);}break;
    case 6:path(c,3,13,3,11,5,6,9,4,15,4,19,6,21,11,21,13);c.drawRoundRect(3,12,7,20,2,2,p);c.drawRoundRect(17,12,21,20,2,2,p);break;
    case 7:c.drawRoundRect(8,3,16,14,4,4,p);path(c,5,11,5,14,8,18,16,18,19,14,19,11);line(c,12,18,12,22);break;
    case 8:c.drawCircle(12,12,8,p);line(c,12,6,12,12);line(c,12,12,17,14);break;
    case 9:path(c,4,17,8,7,12,17,16,7,20,17);break;
    case 10:line(c,5,4,5,20);path(c,19,4,7,12,19,20,19,4);break;
    case 11:p.setStyle(android.graphics.Paint.Style.FILL);path(c,6,3,21,12,6,21,6,3);break;
    case 12:p.setStyle(android.graphics.Paint.Style.FILL);c.drawRoundRect(5,5,19,19,3,3,p);break;
    case 13:path(c,15,5,8,12,15,19);break;
    case 14:line(c,9,6,9,18);line(c,15,6,15,18);break;
    case 15:path(c,4,14,4,20,20,20,20,14);line(c,12,15,12,3);path(c,7,8,12,3,17,8);break;
    case 16:line(c,5,12,19,12);break;
    case 17:line(c,5,5,19,19);line(c,5,19,19,5);break;
    case 18:path(c,5,15,12,8,19,15);break;
    case 19:path(c,5,9,12,16,19,9);break;
    case 20:path(c,9,5,16,12,9,19);break;
    case 21:c.drawCircle(10,10,7,p);line(c,15,15,21,21);break;
    case 22:path(c,3,8,3,4,8,4);path(c,16,4,21,4,21,8);path(c,3,16,3,20,8,20);path(c,16,20,21,20,21,16);line(c,7,12,17,12);break;
    case 23:line(c,4,6,20,6);line(c,4,12,16,12);line(c,4,18,19,18);break;
    case 24:for(int i=0;i<3;i++){float x=5+i*7,y=i==1?15:9;line(c,x,3,x,y-3);line(c,x,y+3,x,21);c.drawRoundRect(x-2,y-3,x+2,y+3,1,1,p);}break;
    case 25:c.drawCircle(6,7,3,p);c.drawCircle(6,17,3,p);line(c,9,8,21,19);line(c,9,16,21,5);break;
    default:for(int i=0;i<4;i++){float h=(i==1||i==2)?7:4;line(c,6+i*4,12-h,6+i*4,12+h);}break;
   }c.restore();}
  @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
  @Override public void setAlpha(int a){p.setAlpha(a);}@Override public void setColorFilter(android.graphics.ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }
 /** Transport buttons draw vector glyphs, not emoji; centered touch area. */
 static final class TransportButton extends Button{
  private int glyph;private GlyphDrawable symbol;private final boolean recordingButton;private boolean active;
  private final android.graphics.Paint ink=new android.graphics.Paint(3);
  TransportButton(Context c,int g,String description,boolean rec){super(c);glyph=g;symbol=new GlyphDrawable(c,g);recordingButton=rec;setText("");setContentDescription(description);setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);setPadding(0,0,0,0);setElevation(0);setStateListAnimator(null);setBackground(new RippleDrawable(ColorStateList.valueOf(0x24ffffff),null,bg(c,0xffffffff,0,24)));}
  void mark(boolean a){if(active!=a){active=a;invalidate();}}
  void glyph(int g){if(glyph!=g){glyph=g;symbol=new GlyphDrawable(getContext(),g);invalidate();}}
  @Override protected void onDraw(android.graphics.Canvas c){
   super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f;
   if(recordingButton){
    float r=Math.min(dp(getContext(),25),Math.min(x,y)-dp(getContext(),2));
    ink.setColor(active?REC:0xff51232e);c.drawCircle(x,y,r,ink);
    ink.setColor(active?FG:REC);
    if(active)c.drawRoundRect(x-r*.36f,y-r*.36f,x+r*.36f,y+r*.36f,r*.09f,r*.09f,ink);
    else c.drawCircle(x,y,r*.76f,ink);
   }else{int r=dp(getContext(),glyph==11||glyph==14?14:11);symbol.setBounds((int)x-r,(int)y-r,(int)x+r,(int)y+r);symbol.draw(c);}
  }
 }
 static TransportButton transport(Context c,int glyph,String description,boolean rec){return new TransportButton(c,glyph,description,rec);}
 static void transportSlot(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-1,1));}
 static void recordState(Button b,boolean rec,boolean connecting){if(b instanceof TransportButton)((TransportButton)b).mark(rec);b.setContentDescription(rec?"Arrêter l’enregistrement":connecting?"Connexion du microphone":"Enregistrer");b.setAlpha(connecting?.55f:1f);}
}
