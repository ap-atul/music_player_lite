package com.atul.musicplayer.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.widget.SearchView;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.atul.musicplayer.MPConstants;
import com.atul.musicplayer.MPPreferences;
import com.atul.musicplayer.R;
import com.atul.musicplayer.activities.SelectedArtistActivity;
import com.atul.musicplayer.adapter.ArtistAdapter;
import com.atul.musicplayer.helper.ListHelper;
import com.atul.musicplayer.listener.ArtistSelectListener;
import com.atul.musicplayer.model.Artist;
import com.atul.musicplayer.viewmodel.MainViewModel;
import com.atul.musicplayer.views.FastScroller;
import com.google.android.material.appbar.MaterialToolbar;

import java.util.ArrayList;
import java.util.List;

public class ArtistsFragment extends Fragment implements SearchView.OnQueryTextListener, ArtistSelectListener {

    private final List<Artist> artistList = new ArrayList<>();
    private MainViewModel viewModel;
    private ArtistAdapter artistAdapter;
    private List<Artist> unchangedList = new ArrayList<>();

    private MaterialToolbar toolbar;
    private SearchView searchView;

    public ArtistsFragment() {
    }

    public static ArtistsFragment newInstance() {
        return new ArtistsFragment();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        View view = inflater.inflate(R.layout.fragment_artists, container, false);

        toolbar = view.findViewById(R.id.search_toolbar);

        RecyclerView recyclerView = view.findViewById(R.id.artist_layout);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(new LinearLayoutManager(getActivity()));
        artistAdapter = new ArtistAdapter(this, artistList);
        recyclerView.setAdapter(artistAdapter);
        FastScroller.attachTo(recyclerView);

        viewModel.getArtistList().observe(getViewLifecycleOwner(), artists -> {
            unchangedList = ListHelper.sortArtists(artists, getSortOrder());
            updateAdapter(unchangedList);
        });
        viewModel.getAlbumList().observe(getViewLifecycleOwner(), albums ->
                viewModel.parseArtistList(albums));

        setUpOptions();
        return view;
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
            } else if (id == R.id.menu_most_albums) {
                setSortOrder(MPConstants.SORT_MOST_ALBUMS);
                return true;
            } else if (id == R.id.menu_least_albums) {
                setSortOrder(MPConstants.SORT_LEAST_ALBUMS);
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
        return MPPreferences.getSortOrder(requireContext(), MPConstants.SETTINGS_SORT_ARTISTS);
    }

    private void setSortOrder(int order) {
        MPPreferences.storeSortOrder(requireContext(), MPConstants.SETTINGS_SORT_ARTISTS, order);
        unchangedList = ListHelper.sortArtists(unchangedList, order);
        updateAdapter(ListHelper.sortArtists(artistList, order));
    }

    private void setUpSearchView() {
        searchView.setOnQueryTextListener(this);
    }

    @Override
    public boolean onQueryTextSubmit(String query) {
        updateAdapter(ListHelper.searchArtistByName(unchangedList, query.toLowerCase()));
        return true;
    }

    @Override
    public boolean onQueryTextChange(String newText) {
        updateAdapter(ListHelper.searchArtistByName(unchangedList, newText.toLowerCase()));
        return true;
    }

    private void updateAdapter(List<Artist> list) {
        artistList.clear();
        artistList.addAll(list);
        artistAdapter.notifyDataSetChanged();
    }

    @Override
    public void selectedArtist(Artist artist) {
        SelectedArtistActivity.start(requireActivity(), artist);
    }
}