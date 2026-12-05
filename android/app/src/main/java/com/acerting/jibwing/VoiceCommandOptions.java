package com.acerting.jibwing;

import android.content.Context;

/** Explicit choices shared by the phone UI and its immutable per-conversation policy. */
final class VoiceCommandOptions {
    static final int[] SECONDS={0,300,600,900,1800,3600};
    /** The choices as the screen names them, in the order of SECONDS. */
    static String[] labels(Context context) {
        String[] labels=new String[SECONDS.length];
        for(int i=0;i<SECONDS.length;i++)labels[i]=SECONDS[i]==0?context.getString(R.string.command_period_ask)
            :SECONDS[i]%3600==0?context.getString(R.string.hours_short,SECONDS[i]/3600)
            :context.getString(R.string.minutes_short,String.valueOf(SECONDS[i]/60));
        return labels;
    }
    static int index(int seconds) {
        for(int i=0;i<SECONDS.length;i++)if(SECONDS[i]==seconds)return i;
        throw new IllegalArgumentException("Choose confirmation every time, or 5, 10, 15, 30 or 60 minutes");
    }
}
