package com.acerting.jibwing;

import android.content.Context;
import android.graphics.BitmapFactory;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

/** A picture the AI made of what it suggests (a pose, where to stand), over the Pocket's view. It opens large; a tap
 *  shrinks it into a corner to compare with the live view, another enlarges it, and ✕ closes it. It lives inside the
 *  viewfinder, so the stick and the recording controls stay free in portrait and landscape. */
final class SuggestionView extends FrameLayout {
    private static final float INSET=0.42f;
    private final ImageView image;private final TextView label;private final ImageButton close;
    private byte[] shown;private boolean inset;

    /** Puts the view over this viewfinder's picture; ✕ calls {@code dismissed}. */
    static SuggestionView over(Viewfinder viewfinder,Runnable dismissed) {
        SuggestionView view=new SuggestionView(viewfinder.getContext());
        view.close.setOnClickListener(clicked->dismissed.run());
        // The last child of the viewfinder: above the picture and its status chips.
        viewfinder.addView(view,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT,Gravity.BOTTOM|Gravity.START));
        return view;
    }

    SuggestionView(Context context) {
        super(context);
        // The viewfinder's own rounded frame, also around the small corner picture.
        setVisibility(GONE);setBackgroundResource(R.drawable.bg_viewfinder);setClipToOutline(true);
        image=new ImageView(context);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(image,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
        label=new TextView(context,null,0,R.style.Text_Overlay);label.setText(R.string.suggestion_label);
        LayoutParams labelPlace=new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT,Gravity.TOP|Gravity.START);
        labelPlace.setMargins(dp(12),dp(12),dp(12),dp(12));addView(label,labelPlace);
        close=new ImageButton(context);close.setImageResource(R.drawable.ic_close);close.setBackgroundResource(R.drawable.bg_overlay_round);
        close.setScaleType(ImageView.ScaleType.FIT_CENTER);close.setPadding(dp(14),dp(14),dp(14),dp(14));
        String closing=context.getString(R.string.suggestion_close);close.setContentDescription(closing);close.setTooltipText(closing);
        LayoutParams closePlace=new LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END);closePlace.setMargins(0,dp(4),dp(4),0);
        addView(close,closePlace);
        setOnClickListener(view->{inset=!inset;arrange();});
    }

    /** Shows this picture, or none; a new one opens large. Called at every redraw: the same picture is decoded once. */
    void show(byte[] picture) {
        if(picture==shown)return;
        shown=picture;
        if(picture==null){image.setImageDrawable(null);setVisibility(GONE);return;}
        image.setImageBitmap(BitmapFactory.decodeByteArray(picture,0,picture.length));
        inset=false;arrange();setVisibility(VISIBLE);
        announceForAccessibility(getContext().getString(R.string.suggestion_label));
    }

    private void arrange() {
        LayoutParams place=(LayoutParams)getLayoutParams();
        int margin=inset?dp(8):0;place.setMargins(margin,margin,margin,margin);setLayoutParams(place);
        label.setVisibility(inset?GONE:VISIBLE);
        setContentDescription(getContext().getString(inset?R.string.suggestion_enlarge:R.string.suggestion_compare));
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        if(!inset){super.onMeasure(widthSpec,heightSpec);return;}
        // A corner of the view, keeping its shape, so the live picture shows around it.
        super.onMeasure(MeasureSpec.makeMeasureSpec(Math.round(MeasureSpec.getSize(widthSpec)*INSET),MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(Math.round(MeasureSpec.getSize(heightSpec)*INSET),MeasureSpec.EXACTLY));
    }

    private int dp(int value){return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,value,getResources().getDisplayMetrics()));}
}
