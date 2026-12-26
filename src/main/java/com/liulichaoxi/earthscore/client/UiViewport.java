package com.liulichaoxi.earthscore.client;

/** Local UI scaling leaves the player's global GUI setting untouched. Input uses the same transform. */
public record UiViewport(float scale,int width,int height){
    public static UiViewport fit(int width,int height){float scale=Math.min(1f,Math.min(width/400f,height/266f));return new UiViewport(scale,(int)(width/scale),(int)(height/scale));}
    public int x(int value){return Math.round(value/scale);}
    public double x(double value){return value/scale;}
}
