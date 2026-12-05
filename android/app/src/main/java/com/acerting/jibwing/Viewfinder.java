package com.acerting.jibwing;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** A 16:9 monitor frame that draws rule-of-thirds guides over the picture, under its overlays. */
public final class Viewfinder extends FrameLayout {
    private final Paint guide=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF image=new RectF();
    private boolean guides,compact;

    public Viewfinder(Context context,AttributeSet attributes) {
        super(context,attributes);
        guide.setColor(context.getColor(R.color.grid));
        guide.setStrokeWidth(getResources().getDisplayMetrics().density);
    }

    void guides(boolean visible){if(guides!=visible){guides=visible;invalidate();}}

    void compact(boolean enabled){if(compact!=enabled){compact=enabled;requestLayout();}}

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        int width=MeasureSpec.getSize(widthSpec);
        int height=compact?Math.round(112*getResources().getDisplayMetrics().density):width*9/16;
        // It stays in place above the scrolling controls, taking at most half the room, or beside them, at most all of
        // its height; the picture is fitted inside.
        if(MeasureSpec.getMode(heightSpec)!=MeasureSpec.UNSPECIFIED) {
            int room=MeasureSpec.getSize(heightSpec);
            height=Math.min(height,((LinearLayout)getParent()).getOrientation()==LinearLayout.VERTICAL?room/2:room);
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
    }

    @Override protected boolean drawChild(Canvas canvas,View child,long time) {
        boolean more=super.drawChild(canvas,child,time);
        if(guides&&child.getId()==R.id.preview&&child instanceof ImageView) {
            Drawable picture=((ImageView)child).getDrawable();
            if(picture!=null) {
                // Guides follow the picture itself, so a portrait or letterboxed frame keeps true thirds.
                image.set(picture.getBounds());((ImageView)child).getImageMatrix().mapRect(image);
                image.offset(child.getLeft()+child.getPaddingLeft(),child.getTop()+child.getPaddingTop());
                for(int third=1;third<3;third++) {
                    float x=image.left+image.width()*third/3,y=image.top+image.height()*third/3;
                    canvas.drawLine(x,image.top,x,image.bottom,guide);canvas.drawLine(image.left,y,image.right,y,guide);
                }
            }
        }
        return more;
    }
}
