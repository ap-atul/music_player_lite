package com.atul.musicplayer.views;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.atul.musicplayer.R;
import com.google.android.material.color.MaterialColors;

import java.util.Collections;
import java.util.List;

/**
 * A scrollbar to drag through long lists. Unlike the one of RecyclerView, the thumb doesn't shrink
 * to a few pixels when the list is long.
 */
public class FastScroller extends RecyclerView.ItemDecoration implements RecyclerView.OnItemTouchListener {

    // only useful for lists of several screens
    private static final int MIN_SCREENS = 3;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int idleColor;
    private final int dragColor;
    private final float thumbHeight;
    private final float thumbWidth;
    private final float touchWidth;
    private final Rect exclusion = new Rect();
    private final List<Rect> exclusions = Collections.singletonList(exclusion);
    private boolean dragging;
    private float dragOffset;

    private FastScroller(RecyclerView view) {
        float density = view.getResources().getDisplayMetrics().density;
        thumbHeight = 48 * density;
        thumbWidth = 4 * density;
        touchWidth = 28 * density;
        idleColor = ContextCompat.getColor(view.getContext(), R.color.scrollbar);
        dragColor = MaterialColors.getColor(view, androidx.appcompat.R.attr.colorPrimary);
    }

    public static void attachTo(RecyclerView view) {
        FastScroller scroller = new FastScroller(view);
        view.addItemDecoration(scroller);
        view.addOnItemTouchListener(scroller);
    }

    private boolean isNeeded(RecyclerView view) {
        return view.computeVerticalScrollRange() > view.getHeight() * MIN_SCREENS;
    }

    private float getThumbTop(RecyclerView view) {
        int scrollable = view.computeVerticalScrollRange() - view.computeVerticalScrollExtent();
        float fraction = scrollable > 0 ? (float) view.computeVerticalScrollOffset() / scrollable : 0;
        return Math.min(1, fraction) * (view.getHeight() - thumbHeight);
    }

    @Override
    public void onDrawOver(@NonNull Canvas canvas, @NonNull RecyclerView view, @NonNull RecyclerView.State state) {
        if (!isNeeded(view)) return;

        float top = getThumbTop(view);
        float right = view.getWidth() - thumbWidth / 2;
        // dragging the thumb must not trigger the back gesture
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exclusion.set((int) (view.getWidth() - touchWidth), (int) top, view.getWidth(), (int) (top + thumbHeight));
            view.setSystemGestureExclusionRects(exclusions);
        }
        paint.setColor(dragging ? dragColor : idleColor);
        canvas.drawRoundRect(right - thumbWidth, top, right, top + thumbHeight, thumbWidth / 2, thumbWidth / 2, paint);
    }

    @Override
    public boolean onInterceptTouchEvent(@NonNull RecyclerView view, @NonNull MotionEvent event) {
        if (event.getActionMasked() != MotionEvent.ACTION_DOWN || !isNeeded(view)) return dragging;

        float top = getThumbTop(view);
        dragging = event.getX() >= view.getWidth() - touchWidth
                && event.getY() >= top && event.getY() <= top + thumbHeight;
        if (dragging) {
            dragOffset = event.getY() - top;
            view.stopScroll();
            view.getParent().requestDisallowInterceptTouchEvent(true);
            view.invalidate();
        }
        return dragging;
    }

    @Override
    public void onTouchEvent(@NonNull RecyclerView view, @NonNull MotionEvent event) {
        if (!dragging) return;

        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE) {
            float fraction = (event.getY() - dragOffset) / (view.getHeight() - thumbHeight);
            scrollTo(view, Math.max(0, Math.min(1, fraction)));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            view.invalidate();
        }
    }

    private void scrollTo(RecyclerView view, float fraction) {
        LinearLayoutManager manager = (LinearLayoutManager) view.getLayoutManager();
        if (manager == null || view.getChildCount() == 0) return;

        int range = view.computeVerticalScrollRange();
        int target = (int) (fraction * (range - view.computeVerticalScrollExtent()));
        float itemHeight = (float) range / manager.getItemCount();
        int position = Math.min(manager.getItemCount() - 1, (int) (target / itemHeight));
        if (manager instanceof GridLayoutManager)
            position -= position % ((GridLayoutManager) manager).getSpanCount();
        manager.scrollToPositionWithOffset(position, (int) (position * itemHeight) - target);
    }

    @Override
    public void onRequestDisallowInterceptTouchEvent(boolean disallowIntercept) {
    }
}
