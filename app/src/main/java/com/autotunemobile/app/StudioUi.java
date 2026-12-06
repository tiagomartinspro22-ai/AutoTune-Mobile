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
 static final int BG=0xff08080c,PANEL=0xff111118,LINE=0xff2b2936,FG=0xfff3f0fa,MUTED=0xffa6a4b7,ACC=0xffb49aff;
 static int dp(Context c,float d){return (int)(d*c.getResources().getDisplayMetrics().density+.5f);}
 static GradientDrawable bg(Context c,int color,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,radius));if(stroke!=0)g.setStroke(dp(c,1),stroke);return g;}
 static TextView label(Context c,String s,int size,int color){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 static LinearLayout panel(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);l.setBackground(bg(c,PANEL,LINE,18));int p=dp(c,12);l.setPadding(p,p,p,p);return l;}
 static void gap(LinearLayout l,int d){View v=new View(l.getContext());l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),d)));}
 static Button button(Context c,String text,boolean primary){Button b=new Button(c);b.setText(text);b.setAllCaps(false);b.setTextColor(primary?0xff171127:FG);b.setTextSize(13);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));styleButton(b,primary);return b;}
 static void styleButton(Button b,boolean selected){Context c=b.getContext();b.setTextColor(selected?0xff171127:FG);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),bg(c,selected?ACC:0xff252638,selected?0:LINE,13),null));}
 static void styleNav(Button b,boolean selected){Context c=b.getContext();b.setTextColor(selected?ACC:MUTED);b.setSelected(selected);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22b49aff),bg(c,selected?0x193e3159:0x00000000,0,9),bg(c,0xffffffff,0,9)));}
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
  Button b=button(c,text,false);b.setTextSize(11);b.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);b.setContentDescription(description);b.setPadding(dp(c,1),dp(c,3),dp(c,1),dp(c,3));b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(c,50));b.setMinimumHeight(dp(c,50));b.setGravity(android.view.Gravity.CENTER);b.setCompoundDrawablesWithIntrinsicBounds(null,new GlyphDrawable(c,glyph),null,null);b.setCompoundDrawablePadding(dp(c,5));styleNav(b,false);return b;
 }
 private static final class LineGlyph extends View {
  private final GlyphDrawable glyph;LineGlyph(Context c,int k){super(c);glyph=new GlyphDrawable(c,k);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);glyph.setBounds(0,0,getWidth(),getHeight());glyph.draw(c);}
 }
 private static final class GlyphDrawable extends android.graphics.drawable.Drawable{
  private final int kind,size;private final android.graphics.Paint p=new android.graphics.Paint(3);
  GlyphDrawable(Context c,int k){kind=k;size=dp(c,21);}
  private void line(android.graphics.Canvas c,float x,float y,float a,float b){c.drawLine(x,y,a,b,p);}
  private void path(android.graphics.Canvas c,float... xy){android.graphics.Path a=new android.graphics.Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
  @Override public void draw(android.graphics.Canvas c){android.graphics.Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);p.setColor(kind>=10?FG:ACC);p.setStyle(android.graphics.Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(android.graphics.Paint.Cap.ROUND);p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
   switch(kind){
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
    case 11:c.drawCircle(12,12,9,p);path(c,10,8,16,12,10,16,10,8);break;
    case 12:c.drawRoundRect(4,4,20,20,3,3,p);break;
    case 13:path(c,15,5,8,12,15,19);break;
    case 14:line(c,9,6,9,18);line(c,15,6,15,18);break;
    default:for(int i=0;i<4;i++){float h=(i==1||i==2)?7:4;line(c,6+i*4,12-h,6+i*4,12+h);}break;
   }c.restore();}
  @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
  @Override public void setAlpha(int a){p.setAlpha(a);}@Override public void setColorFilter(android.graphics.ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }
 /** Transport buttons draw vector glyphs, not emoji; centered touch area. */
 static final class TransportButton extends Button{
  private int glyph;private final boolean recordingButton;private boolean active;
  private final android.graphics.Paint ink=new android.graphics.Paint(3);
  TransportButton(Context c,int g,String description,boolean rec){super(c);glyph=g;recordingButton=rec;setText("");setContentDescription(description);setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);setPadding(0,0,0,0);setElevation(0);setStateListAnimator(null);setBackground(new RippleDrawable(ColorStateList.valueOf(0x24ffffff),null,bg(c,0xffffffff,0,24)));}
  void mark(boolean a){if(active!=a){active=a;invalidate();}}
  void glyph(int g){if(glyph!=g){glyph=g;invalidate();}}
  @Override protected void onDraw(android.graphics.Canvas c){super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f;if(recordingButton){float radius=Math.min(dp(getContext(),21),Math.min(x,y)-dp(getContext(),2));ink.setColor(active?0xfff04d69:0xffc83354);c.drawCircle(x,y,radius,ink);ink.setColor(0xfffaf8fb);if(active)c.drawRoundRect(x-dp(getContext(),7),y-dp(getContext(),7),x+dp(getContext(),7),y+dp(getContext(),7),dp(getContext(),2),dp(getContext(),2),ink);else c.drawCircle(x,y,dp(getContext(),9),ink);}else{GlyphDrawable d=new GlyphDrawable(getContext(),glyph);int r=dp(getContext(),10);d.setBounds((int)x-r,(int)y-r,(int)x+r,(int)y+r);d.draw(c);}}
 }
 static TransportButton transport(Context c,int glyph,String description,boolean rec){return new TransportButton(c,glyph,description,rec);}
 static void transportSlot(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(dp(row.getContext(),54),dp(row.getContext(),50)));}
 static void recordState(Button b,boolean rec,boolean connecting){if(b instanceof TransportButton)((TransportButton)b).mark(rec);b.setContentDescription(rec?"Arrêter l’enregistrement":connecting?"Connexion du microphone":"Enregistrer");b.setAlpha(connecting?.55f:1f);}
}
