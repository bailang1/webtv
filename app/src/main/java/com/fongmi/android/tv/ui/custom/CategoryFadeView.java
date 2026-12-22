package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

public class CategoryFadeView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CategoryFadeView(Context context) {
        this(context, null);
    }

    public CategoryFadeView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            paint.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0x00000000, 0x00000000, 0x52000000, 0x94000000, 0xFF14151B},
                    new float[]{0f, 0.64f, 0.72f, 0.73f, 1f}, Shader.TileMode.CLAMP));
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
    }
}
