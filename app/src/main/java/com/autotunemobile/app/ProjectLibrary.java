package com.autotunemobile.app;

import android.app.*;
import android.content.res.ColorStateList;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.RippleDrawable;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static com.autotunemobile.app.StudioUi.*;

/** Local project browser. Artwork is generated from the project ID; no cover files are written. */
final class ProjectLibrary extends ScrollView {
    private final Activity host;
    private final ProjectPanel projects;
    private final Runnable enter;
    private final LinearLayout list;
    private final EditText search;
    private final TextView empty, count;
    private final ArrayList<View> entries = new ArrayList<>();
    private final LinearLayout body;

    ProjectLibrary(Activity activity, ProjectPanel panel, Runnable open, Runnable virtualMic) {
        super(activity);
        host=activity;
        projects=panel;
        enter=open;
        setFillViewport(true);
        setBackgroundColor(BG);
        body=column(host);
        body.setFocusableInTouchMode(true);
        addView(body,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        LinearLayout wordmark=row(host);
        wordmark.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(wordmark);
        ImageView logo=new ImageView(host);
        logo.setImageResource(R.drawable.hiji_logo);
        wordmark.addView(logo, new LinearLayout.LayoutParams(dp(host,40),dp(host,40)));
        TextView brand=heading(host,"hiji",31);
        brand.setLetterSpacing(-.05f);
        brand.setPadding(dp(host,7),0,0,dp(host,4));
        wordmark.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button vm=button(host,"Micro virtuel",false);
        vm.setTextSize(12);
        vm.setCompoundDrawablesWithIntrinsicBounds(new GlyphDrawable(host,7),null,null,null);
        vm.setCompoundDrawablePadding(dp(host,7));
        vm.setOnClickListener(v->virtualMic.run());
        wordmark.addView(vm);
        gap(body,20);

        FrameLayout hero=new FrameLayout(host);
        hero.setBackground(bg(host,0xffd0baff,0,24));
        hero.setClipToOutline(true);
        hero.setMinimumHeight(dp(host,146));
        hero.setForeground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),null,bg(host,FG,0,24)));
        hero.addView(new Groove(host,0,true),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout intro=column(host);
        int p=dp(host,20);
        intro.setPadding(p,p,p,p);
        TextView tag=caption(host,"STUDIO MOBILE");
        tag.setTextColor(0xff463063);
        intro.addView(tag);
        gap(intro,6);
        TextView title=heading(host,"Nouveau projet",23);
        title.setTextColor(0xff1a112b);
        intro.addView(title);
        gap(intro,15);
        TextView plus=label(host,"+",26,FG);
        plus.setBackground(bg(host,0xff211831,0,22));
        plus.setGravity(Gravity.CENTER);
        intro.addView(plus,new LinearLayout.LayoutParams(dp(host,42),dp(host,42)));
        hero.addView(intro,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_VERTICAL));
        hero.setFocusable(true);
        hero.setContentDescription("Créer un nouveau projet");
        hero.setOnClickListener(v->create());
        body.addView(hero,new LinearLayout.LayoutParams(-1,-2));
        gap(body,20);

        LinearLayout bar=row(host);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(bar);
        bar.addView(heading(host,"Mes projets",22),new LinearLayout.LayoutParams(0,-2,1));
        count=caption(host,"");
        bar.addView(count);
        Button find=icon(host,21,"Rechercher un projet");
        iconSlot(bar,find);
        search=new EditText(host);
        editor(search);
        search.setHint("Rechercher un morceau");
        search.setSingleLine(true);
        search.setVisibility(GONE);
        body.addView(search);
        find.setOnClickListener(v->{
            boolean expand=search.getVisibility()!=VISIBLE;
            search.setText("");
            search.setVisibility(expand?VISIBLE:GONE);
            if(expand) {
                search.requestFocus();
                search.post(()->host.getSystemService(android.view.inputmethod.InputMethodManager.class)
                        .showSoftInput(search,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT));
            } else hideKeyboard();
        });
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){filter();}
            public void afterTextChanged(Editable e){}
        });
        list=column(host);
        body.addView(list);
        empty=label(host,"",15,MUTED);
        empty.setPadding(0,p,0,p);
        body.addView(empty);
    }

    private void hideKeyboard(){
        host.getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(getWindowToken(),0);
        body.requestFocus();
    }
    private void create(){
        hideKeyboard();
        LinearLayout panel=column(host);
        int p=dp(host,20);
        panel.setPadding(p,p,p,0);
        EditText name=new EditText(host);
        editor(name);
        name.setSingleLine(true);
        name.setHint("Nom du morceau");
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(80)});
        panel.addView(name);
        new AlertDialog.Builder(host).setTitle("Nouveau projet").setView(panel)
                .setNegativeButton("Annuler",null).setPositiveButton("Créer",(d,w)->{
                    if(projects.createProject(name.getText().toString())) enter.run();
                    else Toast.makeText(host,"Création impossible",Toast.LENGTH_LONG).show();
                }).show();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        int pad=Math.max(dp(host,18),(w-dp(host,680))/2);
        body.setPadding(pad,dp(host,14),pad,dp(host,24));
    }
    private void filter(){
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown=0;
        for(View entry:entries){
            boolean match=((String)entry.getTag()).contains(q);
            entry.setVisibility(match?VISIBLE:GONE);
            if(match) shown++;
        }
        count.setText(Integer.toString(shown));
        empty.setText(entries.isEmpty()?"Crée un projet pour enregistrer ta voix ou importer une instru.":"Aucun titre trouvé.");
        empty.setVisibility(shown==0?VISIBLE:GONE);
    }
    void refresh(){
        list.removeAllViews();
        entries.clear();
        search.setText("");
        search.setVisibility(GONE);
        for(String id:projects.projectIds()){
            String name=id.replaceFirst("_[0-9]+$","");
            String date="Projet local";
            try {
                long time=Long.parseLong(id.substring(id.lastIndexOf('_')+1));
                date="Créé le "+android.text.format.DateFormat.format("dd/MM/yyyy  ·  HH:mm",time);
            } catch(NumberFormatException ignored){}
            LinearLayout lane=row(host);
            lane.setGravity(Gravity.CENTER_VERTICAL);
            lane.setTag(name.toLowerCase(Locale.ROOT));
            lane.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22c2a9ff),null,bg(host,FG,0,12)));
            lane.setFocusable(true);
            lane.setContentDescription(name+", "+date);
            lane.setOnClickListener(v->{
                hideKeyboard();
                if(projects.openProject(id))enter.run();
                else {Toast.makeText(host,"Projet indisponible",Toast.LENGTH_SHORT).show();refresh();}
            });
            int p=dp(host,13);
            lane.setPadding(0,p,0,p);
            lane.addView(new Groove(host,id.hashCode(),false),new LinearLayout.LayoutParams(dp(host,52),dp(host,52)));
            LinearLayout labels=column(host);
            labels.setPadding(p,0,p,0);
            TextView title=heading(host,name,16);
            ellipsis(title);
            labels.addView(title);
            gap(labels,3);
            labels.addView(label(host,date,12,MUTED));
            lane.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            lane.addView(new LineGlyph(host,20),new LinearLayout.LayoutParams(dp(host,22),dp(host,22)));
            entries.add(lane);
            list.addView(lane);
        }
        filter();
    }

    /** Vinyl grooves and reflected light, clipped by the sleeve. */
    private static final class Groove extends View {
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int seed;
        private final boolean banner;
        private Shader light;
        private float x,y,r;
        Groove(Context c,int id,boolean hero){
            super(c);seed=id;banner=hero;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            if(!hero){setBackground(bg(c,track(id),0,12));setClipToOutline(true);}
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            x=w*(banner?.94f:.58f);
            y=h*(banner?.66f:.56f);
            r=banner?Math.min(h*.89f,w*.31f):w*.53f;
            light=new SweepGradient(x,y,new int[]{0xff111018,0xff514964,0xff161421,0xff080811,
                0xff28253a,0xff716585,0xff191721,0xff111018},null);
        }
        @Override protected void onDraw(Canvas c){
            c.rotate(Math.floorMod(seed,90)-14,x,y);
            ink.setShader(light);
            ink.setStyle(Paint.Style.FILL);
            c.drawCircle(x,y,r,ink);
            ink.setShader(null);
            ink.setStyle(Paint.Style.STROKE);
            ink.setColor(0x55c4b8db);
            ink.setStrokeWidth(Math.max(1,r*.003f));
            int rings=banner?32:9;
            for(int i=0;i<rings;i++) c.drawCircle(x,y,r*(.36f+i*.62f/rings),ink);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(banner?0xffffa899:track(seed+2));
            c.drawCircle(x,y,r*.305f,ink);
            ink.setColor(BG);
            c.drawCircle(x,y,r*.055f,ink);
        }
    }
}
