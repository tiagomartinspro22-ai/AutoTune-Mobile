package com.autotunemobile.app;
public class WavePreviewTest{
 public static void main(String[] args){float[] p=WavePreview.splice(new float[]{.2f,.2f},0,10,new float[]{.8f,.8f},4,2,0,10);if(p[0]!=.2f||p[255]!=.8f||p[511]!=.2f)throw new AssertionError("splice preview");float[] extended=WavePreview.splice(new float[]{.2f},2,2,new float[]{.8f},6,2,2,6);if(extended[0]!=.2f||extended[255]!=0||extended[511]!=.8f)throw new AssertionError("gap and extension");System.out.println("Waveform handoff preview OK");}
}
