package com.fongmi.android.tv.ui.custom;

import android.graphics.Path;
import android.graphics.RectF;

/** 连续圆角轮廓（从 quiet-tv 的 SurfaceCorners 取 path 部分）。 */
final class SurfaceCorners {

    private SurfaceCorners() {
    }

    static void path(Path path, RectF b, float radius) {
        path.reset();
        if (b.isEmpty()) return;
        float half = Math.min(b.width(), b.height()) / 2;
        if (radius >= half - Math.ulp(half)) {
            path.addRoundRect(b, half, half, Path.Direction.CW);
            return;
        }
        if (radius <= 0) {
            path.addRect(b, Path.Direction.CW);
            return;
        }
        float extent = 1.528665f * radius, l = b.left, t = b.top, r = b.right, d = b.bottom;
        float ex = Math.min(extent, b.width() / 2), ey = Math.min(extent, b.height() / 2);
        float ax = 1.08849f * radius - .24304622f * (extent - ex), ay = 1.08849f * radius - .24304622f * (extent - ey);
        float bx = .868407f * radius - .09156464f * (extent - ex), by = .868407f * radius - .09156464f * (extent - ey);
        float c = .631494f * radius, h = .0749114f * radius, u = .372824f * radius, v = .16906f * radius;
        path.moveTo(l + ex, t);
        path.lineTo(r - ex, t);
        path.cubicTo(r - ax, t, r - bx, t, r - c, t + h);
        path.cubicTo(r - u, t + v, r - v, t + u, r - h, t + c);
        path.cubicTo(r, t + by, r, t + ay, r, t + ey);
        path.lineTo(r, d - ey);
        path.cubicTo(r, d - ay, r, d - by, r - h, d - c);
        path.cubicTo(r - v, d - u, r - u, d - v, r - c, d - h);
        path.cubicTo(r - bx, d, r - ax, d, r - ex, d);
        path.lineTo(l + ex, d);
        path.cubicTo(l + ax, d, l + bx, d, l + c, d - h);
        path.cubicTo(l + u, d - v, l + v, d - u, l + h, d - c);
        path.cubicTo(l, d - by, l, d - ay, l, d - ey);
        path.lineTo(l, t + ey);
        path.cubicTo(l, t + ay, l, t + by, l + h, t + c);
        path.cubicTo(l + v, t + u, l + u, t + v, l + c, t + h);
        path.cubicTo(l + bx, t, l + ax, t, l + ex, t);
        path.close();
    }

    private static final ThreadLocal<Path> DRAW_PATH = new ThreadLocal<Path>() {
        @Override protected Path initialValue() { return new Path(); }
    };

    static void draw(android.graphics.Canvas canvas, RectF bounds, float rx, float ry, android.graphics.Paint paint) {
        Path path = DRAW_PATH.get();
        path(path, bounds, Math.min(rx, ry));
        canvas.drawPath(path, paint);
    }
}
