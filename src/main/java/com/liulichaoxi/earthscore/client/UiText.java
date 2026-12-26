package com.liulichaoxi.earthscore.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.*;

/** Explicit paragraphs and bounded line counts keep translations inside their own panels. */
public final class UiText {
    public static List<FormattedCharSequence> lines(Font font,String text,int width){
        List<FormattedCharSequence> out=new ArrayList<>();
        for(String paragraph:text.replace("\\n","\n").replace("\r","").split("\n",-1)){
            if(paragraph.isEmpty())out.add(FormattedCharSequence.EMPTY);
            else if(paragraph.codePoints().noneMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN))out.addAll(font.split(Component.literal(paragraph),width));
            else{
                // Vanilla prefers whitespace breaks; that leaves Chinese phrases like “井口 3” on their own line.
                // CJK can break between characters, while Latin words and number/unit pairs stay together.
                var matcher=java.util.regex.Pattern.compile("[0-9]+(?:[.–/\\-][0-9]+)*(?:\\h*(?:(?:km|mB|FE|GPa|MPa|m|s|°C)(?![A-Za-z])|℃|秒|格|个|米|台|份|页|级|次|周期|%))?|[A-Za-z]+(?:[-'][A-Za-z]+)*|\\h+|.").matcher(paragraph);
                List<String> line=new ArrayList<>();
                while(matcher.find()){
                    String token=matcher.group();if(line.isEmpty()&&token.isBlank())continue;
                    if(font.width(String.join("",line)+token)>width&&!line.isEmpty()){
                        String carry="";
                        if("，。；：！？、）】》,.!?;:)".contains(token)&&line.size()>1)carry=line.removeLast();
                        out.add(Component.literal(String.join("",line).stripTrailing()).getVisualOrderText());line.clear();if(!carry.isEmpty())line.add(carry.stripLeading());
                    }
                    if(line.isEmpty()&&token.isBlank())continue;
                    if(font.width(token)>width){for(var part:font.split(Component.literal(token),width))out.add(part);}
                    else line.add(token);
                }
                if(!line.isEmpty())out.add(Component.literal(String.join("",line).stripTrailing()).getVisualOrderText());
            }
        }
        return out;
    }
    public static String ellipsize(Font font,String text,int width){
        if(font.width(text)<=width)return text;
        return font.plainSubstrByWidth(text,Math.max(0,width-font.width("…")))+"…";
    }
    public static void draw(GuiGraphics g,Font font,List<FormattedCharSequence> lines,int first,int x,int y,int height,int color){
        int count=height/(font.lineHeight+1);for(int i=0;i<count&&first+i<lines.size();i++)g.drawString(font,lines.get(first+i),x,y+i*(font.lineHeight+1),color,false);
    }
    public static void bounded(GuiGraphics g,Font font,Component text,int x,int y,int width,int height,int color){draw(g,font,lines(font,text.getString(),width),0,x,y,height,color);}
    private UiText(){}
}
