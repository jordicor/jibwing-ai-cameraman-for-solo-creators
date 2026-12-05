package com.acerting.jibwing;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** The companion's presence: still when idle, a slow breath while listening, a quick pulse while talking. */
public final class CompanionOrb extends View {
    enum Phase {OFF,CONNECTING,READY,LISTENING,TALKING}
    private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG),core=new Paint(Paint.ANTI_ALIAS_FLAG),arc=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds=new RectF();private final Matrix scale=new Matrix();
    private Phase phase=Phase.OFF;private float wave;private ValueAnimator animator;
    private RadialGradient halo,body;

    public CompanionOrb(Context context,AttributeSet attributes) {
        super(context,attributes);
        arc.setStyle(Paint.Style.STROKE);arc.setStrokeCap(Paint.Cap.ROUND);arc.setStrokeWidth(3*getResources().getDisplayMetrics().density);
        paint(context.getColor(R.color.text_tertiary));
    }

    void phase(Phase next) {
        if(next==phase)return;
        phase=next;
        paint(getContext().getColor(switch(next){
            case OFF->R.color.text_tertiary;case CONNECTING,READY,TALKING->R.color.accent;case LISTENING->R.color.listening;
        }));
        restart();
    }

    /** Unit-radius gradients, scaled per frame, so animation allocates nothing. */
    private void paint(int color) {
        int clear=color&0x00FFFFFF;
        halo=new RadialGradient(0,0,1,new int[]{(phase==Phase.OFF?0x22:0x66)<<24|clear,clear},null,Shader.TileMode.CLAMP);
        body=new RadialGradient(-.35f,-.35f,1.6f,new int[]{0xFFFFFFFF,color,clear|0xCC000000},new float[]{0,.45f,1},Shader.TileMode.CLAMP);
        glow.setShader(halo);core.setShader(body);arc.setColor(color);
    }

    private void restart() {
        if(animator!=null){animator.cancel();animator=null;}
        wave=0;
        long period=switch(phase){case CONNECTING->1100;case LISTENING->2600;case TALKING->900;default->0;};
        if(period>0&&isShown()) {
            animator=ValueAnimator.ofFloat(0,1);animator.setDuration(period);animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(update->{wave=(float)update.getAnimatedValue();invalidate();});animator.start();
        }
        invalidate();
    }

    // The View constructor can report visibility before this class's fields exist.
    @Override protected void onVisibilityChanged(View changed,int visibility){super.onVisibilityChanged(changed,visibility);if(phase!=null)restart();}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(phase!=null)restart();}
    @Override protected void onDetachedFromWindow(){if(animator!=null)animator.cancel();animator=null;super.onDetachedFromWindow();}

    @Override protected void onDraw(Canvas canvas) {
        float cx=getWidth()/2f,cy=getHeight()/2f,radius=Math.min(cx,cy);
        float breath=phase==Phase.CONNECTING?0:(float)(0.5-0.5*Math.cos(2*Math.PI*wave));
        float outer=radius*(0.78f+0.22f*breath),inner=radius*(0.46f+0.05f*breath);
        scale.setScale(outer,outer);scale.postTranslate(cx,cy);halo.setLocalMatrix(scale);
        canvas.drawCircle(cx,cy,outer,glow);
        scale.setScale(inner,inner);scale.postTranslate(cx,cy);body.setLocalMatrix(scale);
        canvas.drawCircle(cx,cy,inner,core);
        if(phase==Phase.CONNECTING) {
            float ring=radius*0.7f;bounds.set(cx-ring,cy-ring,cx+ring,cy+ring);
            canvas.drawArc(bounds,360*wave-90,90,false,arc);
        }
    }
}
