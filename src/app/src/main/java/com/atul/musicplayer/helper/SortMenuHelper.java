package com.atul.musicplayer.helper;

import android.view.Menu;
import android.view.MenuItem;

import com.atul.musicplayer.R;

public class SortMenuHelper {

    // in the order of the MPConstants.SORT_ values
    private static final int[] ITEMS = {
            R.id.menu_sort_asc,
            R.id.menu_sort_dec,
            R.id.menu_newest_first,
            R.id.menu_oldest_first,
            R.id.menu_most_songs,
            R.id.menu_least_songs,
            R.id.menu_longest_dur,
            R.id.menu_shortest_dur,
            R.id.menu_most_albums,
            R.id.menu_least_albums,
    };

    private static final int[] ICONS = {
            R.drawable.ic_sort_a_z,
            R.drawable.ic_sort_z_a,
            R.drawable.ic_sort_newest,
            R.drawable.ic_sort_oldest,
            R.drawable.ic_sort_most_songs,
            R.drawable.ic_sort_least_songs,
            R.drawable.ic_sort_longest,
            R.drawable.ic_sort_shortest,
            R.drawable.ic_sort_most_albums,
            R.drawable.ic_sort_least_albums,
    };

    /**
     * @return one of the MPConstants.SORT_ values, or -1 when it's another menu item
     */
    public static int getSortOrder(MenuItem item) {
        for (int order = 0; order < ITEMS.length; order++)
            if (ITEMS[order] == item.getItemId()) return order;

        return -1;
    }

    /**
     * Marks the selected order in the menu and shows its icon in the toolbar.
     */
    public static void setSortOrder(Menu menu, int order) {
        MenuItem item = order >= 0 && order < ITEMS.length ? menu.findItem(ITEMS[order]) : null;
        if (item == null) return;

        item.setChecked(true);
        menu.findItem(R.id.menu_sort).setIcon(ICONS[order]);
    }
}
