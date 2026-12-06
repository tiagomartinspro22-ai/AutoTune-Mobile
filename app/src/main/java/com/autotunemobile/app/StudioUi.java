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
 static final int BG=0xff050507,PANEL=0xff111118,LINE=0xff272735,FG=0xfff1edff,MUTED=0xffa6a4c0,ACC=0xffb49aff;
 static int dp(Context c,float d){return (int)(d*c.getResources().getDisplayMetrics().density+.5f);}
 static GradientDrawable bg(Context c,int color,int stroke,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(c,radius));if(stroke!=0)g.setStroke(dp(c,1),stroke);return g;}
 static TextView label(Context c,String s,int size,int color){TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 static LinearLayout panel(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.VERTICAL);l.setBackground(bg(c,PANEL,LINE,18));int p=dp(c,12);l.setPadding(p,p,p,p);return l;}
 static void gap(LinearLayout l,int d){View v=new View(l.getContext());l.addView(v,new LinearLayout.LayoutParams(1,dp(l.getContext(),d)));}
 static Button button(Context c,String text,boolean primary){Button b=new Button(c);b.setText(text);b.setAllCaps(false);b.setTextColor(primary?0xff171127:FG);b.setTextSize(13);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setMinHeight(dp(c,48));b.setMinimumHeight(dp(c,48));styleButton(b,primary);return b;}
 static void styleButton(Button b,boolean selected){Context c=b.getContext();b.setTextColor(selected?0xff171127:FG);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),bg(c,selected?ACC:0xff252638,selected?0:LINE,13),null));}
 static void styleNav(Button b,boolean selected){Context c=b.getContext();b.setTextColor(selected?ACC:MUTED);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22ffffff),bg(c,selected?0xff302747:PANEL,selected?0xff66518d:0,12),null));}
 static LinearLayout row(Context c){LinearLayout l=new LinearLayout(c);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
 static void weighted(LinearLayout r,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(r.getContext(),3),dp(r.getContext(),3),dp(r.getContext(),3),dp(r.getContext(),3));r.addView(v,p);}
}
