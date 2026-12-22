package com.fongmi.android.tv.ui.custom;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Vod;
import com.fongmi.android.tv.utils.ImgUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Overlapping "cover flow" style hero carousel: the center card is at front and
 * the next cards are stacked behind it on the left / right.
 */
public class HeroCarouselView extends FrameLayout {

    public interface Listener {
        void onHeroChanged(@NonNull Vod vod);

        void onHeroClick(@NonNull Vod vod);

        void onHeroSeed(@NonNull Vod vod, int seed);
    }

    private static final int COUNT = 5;
    private static final long INTERVAL = 4500L;
    private static final long DURATION = 600L;
    private static final float CENTER_WIDTH = 0.62f;
    private static final float STEP = 0.30f;

    private final ImageView[] views = new ImageView[COUNT];
    private final List<Vod> items = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Listener listener;

    private int center = 0;
    private float offset = 0f;
    private ValueAnimator animator;
    private boolean paused = false;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (items.size() > 1 && !paused) animateTo(offset + 1f);
            else schedule();
        }
    };

    public HeroCarouselView(@NonNull Context context) {
        this(context, null);
    }

    public HeroCarouselView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public HeroCarouselView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    /** Douban thumbnail -> large poster. */
    public static String heroPic(String pic) {
        if (pic == null) return null;
        if (pic.contains("/view/photo/s_ratio_poster/")) return pic.replace("/view/photo/s_ratio_poster/", "/view/photo/l_ratio_poster/");
        return pic;
    }

    private void init() {
        setClipChildren(false);
        setClipToPadding(false);
        for (int i = 0; i < COUNT; i++) {
            final int index = i;
            ImageView view = new ImageView(getContext());
            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
            view.setBackgroundResource(R.drawable.shape_hero_bg);
            view.setClipToOutline(true);
            view.setVisibility(View.GONE);
            view.setOnClickListener(v -> onClick(index));
            addView(view);
            views[i] = view;
        }
    }

    public Vod getCurrent() {
        return center < items.size() ? items.get(center) : null;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
        if (paused) handler.removeCallbacks(tick);
        else schedule();
    }

    public void setItems(List<Vod> list) {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        handler.removeCallbacks(tick);
        items.clear();
        if (list != null) items.addAll(list);
        while (items.size() > COUNT) items.remove(items.size() - 1);
        center = 0;
        offset = 0f;
        for (int i = 0; i < COUNT; i++) {
            ImageView v = views[i];
            if (i < items.size()) {
                Vod vod = items.get(i);
                ImgUtil.load(vod.getName(), heroPic(vod.getPic()), v);
                requestSeed(vod);
            } else {
                v.setVisibility(View.GONE);
            }
        }
        apply();
        schedule();
        if (listener != null && !items.isEmpty()) listener.onHeroChanged(items.get(0));
    }

    private void requestSeed(final Vod vod) {
        final String pic = vod.getPic();
        if (pic == null || pic.isEmpty()) return;
        Integer cached = HomeBackdrop.seedOf(pic);
        if (cached != null) {
            notifySeed(vod, cached);
            return;
        }
        try {
            Glide.with(this).asBitmap().load(ImgUtil.getUrl(heroPic(pic))).override(64, 64).into(new CustomTarget<Bitmap>() {
                @Override
                public void onResourceReady(@NonNull Bitmap resource, @Nullable Transition<? super Bitmap> transition) {
                    Integer seed = ImagePalette.seedOf(resource);
                    HomeBackdrop.put(pic, seed);
                    if (seed != null) notifySeed(vod, seed);
                }

                @Override
                public void onLoadCleared(@Nullable Drawable placeholder) {
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void notifySeed(Vod vod, int seed) {
        if (listener != null && getCurrent() == vod) listener.onHeroSeed(vod, seed);
    }

    public void release() {
        handler.removeCallbacks(tick);
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(tick);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        schedule();
    }

    private void schedule() {
        handler.removeCallbacks(tick);
        if (items.size() > 1 && !paused) handler.postDelayed(tick, INTERVAL);
    }

    private float distance(int i) {
        float d = (i - offset) % COUNT;
        if (d > COUNT / 2f) d -= COUNT;
        if (d < -COUNT / 2f) d += COUNT;
        return d;
    }

    private void animateTo(float target) {
        if (animator != null) animator.cancel();
        handler.removeCallbacks(tick);
        animator = ValueAnimator.ofFloat(offset, target);
        animator.setDuration(DURATION);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            offset = (float) a.getAnimatedValue();
            apply();
            updateCenter();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                offset = ((offset % COUNT) + COUNT) % COUNT;
                center = Math.round(offset) % COUNT;
                apply();
                schedule();
            }
        });
        animator.start();
    }

    private void updateCenter() {
        int c = ((Math.round(offset) % COUNT) + COUNT) % COUNT;
        if (c == center) return;
        center = c;
        if (listener != null && c < items.size()) listener.onHeroChanged(items.get(c));
    }

    private void onClick(int index) {
        if (index >= items.size()) return;
        float d = distance(index);
        if (Math.abs(d) < 0.5f) {
            if (listener != null) listener.onHeroClick(items.get(index));
        } else {
            animateTo(offset + d);
        }
    }

    private void apply() {
        int w = getWidth();
        if (w <= 0) return;
        float step = w * STEP;
        for (int i = 0; i < COUNT; i++) {
            ImageView v = views[i];
            if (i >= items.size()) {
                v.setVisibility(View.GONE);
                continue;
            }
            float d = distance(i);
            float ad = Math.abs(d);
            v.setVisibility(ad <= 2.3f ? View.VISIBLE : View.INVISIBLE);
            v.setTranslationX(d * step);
            v.setTranslationY(ad * 6f * getResources().getDisplayMetrics().density);
            v.setScaleX(1f - Math.min(ad, 2.5f) * 0.12f);
            v.setScaleY(1f - Math.min(ad, 2.5f) * 0.12f);
            v.setAlpha(Math.max(0f, 1f - ad * 0.30f));
            v.setTranslationZ(10f - ad * 4f);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int cw = (int) (w * CENTER_WIDTH);
        int ws = MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY);
        int hs = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
        for (ImageView v : views) v.measure(ws, hs);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        int cw = (int) (w * CENTER_WIDTH);
        int left = (w - cw) / 2;
        for (ImageView v : views) v.layout(left, 0, left + cw, h);
        apply();
    }
}
