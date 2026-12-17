package com.autotunemobile.app;
public final class StudioScaleTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    public static void main(String[] args) {
        check("01:00.00".equals(StudioScale.clock(59.999f)));
        check("00:00.00".equals(StudioScale.clock(-2)));
        check("120:00.00".equals(StudioScale.clock(7200f)));
        check(StudioScale.anchor(6,12,6,9,86400)==7.5f);
        check(StudioScale.anchor(0,12,48,1,86400)==0);
        check(StudioScale.anchor(95,5,20,99,100)==80);
        check(StudioScale.drag(5,100,-25)==0 && StudioScale.drag(75,100,150)==100);
        check(StudioScale.drag(0,200,75)==100);
        check(StudioScale.meter(Float.NaN)==0 && StudioScale.meter(0)==0 && StudioScale.meter(2)==1);
        check(Math.abs(StudioScale.meter(.1f)-2f/3)<.001f);
        for (float span:StudioScale.WINDOWS) {
            for(int width=140;width<=900;width+=20){
                float step=StudioScale.tick(span,width);
                check(step>0 && step*width/span>=43.99f);
            }
        }
        System.out.println("Time, drag, gain and anchored zoom passed");
    }
}
