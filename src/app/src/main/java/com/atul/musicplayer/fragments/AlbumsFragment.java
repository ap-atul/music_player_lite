package com.atul.musicplayer.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.atul.musicplayer.MPConstants;
import com.atul.musicplayer.MPPreferences;
import com.atul.musicplayer.R;
import com.atul.musicplayer.activities.SelectedAlbumActivity;
import com.atul.musicplayer.adapter.AlbumsAdapter;
import com.atul.musicplayer.helper.ListHelper;
import com.atul.musicplayer.listener.AlbumSelectListener;
import com.atul.musicplayer.model.Album;
import com.atul.musicplayer.viewmodel.MainViewModel;
import com.atul.musicplayer.views.FastScroller;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.List;

public class AlbumsFragment extends Fragment implements AlbumSelectListener, SearchView.OnQueryTextListener {

    private final List<Album> albumList = new ArrayList<>();
    private AlbumsAdapter albumsAdapter;
    private List<Album> unchangedList = new ArrayList<>();
    private MainViewModel viewModel;

    private MaterialToolbar toolbar;
    private SearchView searchView;

    public AlbumsFragment() {
    }

    public static AlbumsFragment newInstance() {
        return new AlbumsFragment();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_albums, container, false);

        toolbar = view.findViewById(R.id.search_toolbar);

        RecyclerView recyclerView = view.findViewById(R.id.albums_layout);
        recyclerView.setLayoutManager(new GridLayoutManager(requireActivity(), 2));
        albumsAdapter = new AlbumsAdapter(albumList, this);
        recyclerView.setAdapter(albumsAdapter);
        FastScroller.attachTo(recyclerView);

        viewModel.getAlbumList().observe(getViewLifecycleOwner(), this::setUpAlbumListView);
        viewModel.getSongsList().observe(getViewLifecycleOwner(), songs -> {
            viewModel.parseAlbumList(songs);
        });

        setUpOptions();
        return view;
    }

    private void setUpAlbumListView(List<Album> albums) {
        unchangedList = ListHelper.sortAlbums(albums, getSortOrder());
        updateAdapter(unchangedList);
    }

    private void setUpOptions() {
        toolbar.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();

            if (id == R.id.search) {
                searchView = (SearchView) item.getActionView();
                setUpSearchView();
                return true;
            } else if (id == R.id.menu_sort_asc) {
                setSortOrder(MPConstants.SORT_A_Z);
                return true;
            } else if (id == R.id.menu_sort_dec) {
                setSortOrder(MPConstants.SORT_Z_A);
                return true;
            } else if (id == R.id.menu_most_songs) {
                setSortOrder(MPConstants.SORT_MOST_SONGS);
                return true;
            } else if (id == R.id.menu_least_songs) {
                setSortOrder(MPConstants.SORT_LEAST_SONGS);
                return true;
            } else if (id == R.id.menu_longest_dur) {
                setSortOrder(MPConstants.SORT_LONGEST);
                return true;
            } else if (id == R.id.menu_shortest_dur) {
                setSortOrder(MPConstants.SORT_SHORTEST);
                return true;
            }

            return false;
        });
        toolbar.setNavigationOnClickListener(v -> {
            if (searchView == null || searchView.isIconified())
                requireActivity().finish();
        });
    }

    private int getSortOrder() {
        return MPPreferences.getSortOrder(requireContext(), MPConstants.SETTINGS_SORT_ALBUMS);
    }

    private void setSortOrder(int order) {
        MPPreferences.storeSortOrder(requireContext(), MPConstants.SETTINGS_SORT_ALBUMS, order);
        unchangedList = ListHelper.sortAlbums(unchangedList, order);
        updateAdapter(ListHelper.sortAlbums(albumList, order));
    }

    private void setUpSearchView() {
        searchView.setOnQueryTextListener(this);
    }

    @Override
    public boolean onQueryTextSubmit(String query) {
        updateAdapter(ListHelper.searchByAlbumName(unchangedList, query.toLowerCase()));
        return true;
    }

    @Override
    public boolean onQueryTextChange(String newText) {
        updateAdapter(ListHelper.searchByAlbumName(unchangedList, newText.toLowerCase()));
        return true;
    }

    private void updateAdapter(List<Album> list) {
        albumList.clear();
        albumList.addAll(list);
        albumsAdapter.notifyDataSetChanged();
    }

    @Override
    public void selectedAlbum(Album album) {
        SelectedAlbumActivity.start(requireActivity(), album);
    }
}