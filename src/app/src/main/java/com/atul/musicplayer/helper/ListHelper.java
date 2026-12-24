package com.atul.musicplayer.helper;

import com.atul.musicplayer.MPConstants;
import com.atul.musicplayer.model.Album;
import com.atul.musicplayer.model.Artist;
import com.atul.musicplayer.model.Music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class ListHelper {

    public static List<Music> searchMusicByName(List<Music> list, String query) {
        List<Music> filterList = new ArrayList<>();
        for (Music m : list) {
            if ((m.title.toLowerCase().contains(query) || m.displayName.toLowerCase().contains(query)) ||
                    (m.artist.toLowerCase().contains(query) || m.album.toLowerCase().contains(query))) {
                filterList.add(m);
            }
        }
        return filterList;
    }

    public static List<Music> sortMusicByDateAdded(List<Music> list, boolean reverse) {
        List<Music> newList = new ArrayList<>(list);
        Collections.sort(newList, new SongComparator(MPConstants.SORT_MUSIC_BY_DATE_ADDED));

        if (reverse)
            Collections.reverse(newList);

        return newList;
    }

    public static List<Music> sortMusic(List<Music> list, boolean reverse) {
        List<Music> newList = new ArrayList<>(list);
        Collections.sort(newList, new SongComparator(MPConstants.SORT_MUSIC_BY_TITLE));

        if (reverse)
            Collections.reverse(newList);

        return newList;
    }

    public static List<Artist> searchArtistByName(List<Artist> artistList, String query) {
        List<Artist> filterList = new ArrayList<>();
        for (Artist a : artistList) {
            if (a.name.toLowerCase().contains(query)) {
                filterList.add(a);
            }
        }
        return filterList;
    }

    public static List<Artist> sortArtistByName(List<Artist> artistList, boolean reverse) {
        List<Artist> list = new ArrayList<>(artistList);
        Collections.sort(list, new ArtistComparator(MPConstants.SORT_ARTIST_BY_NAME));

        if (reverse)
            Collections.reverse(list);

        return list;
    }

    public static List<Artist> sortArtistBySongs(List<Artist> artistList, boolean reverse) {
        List<Artist> list = new ArrayList<>(artistList);
        Collections.sort(list, new ArtistComparator(MPConstants.SORT_ARTIST_BY_SONGS));

        if (reverse)
            Collections.reverse(list);

        return list;
    }

    public static List<Artist> sortArtistByAlbums(List<Artist> artistList, boolean reverse) {
        List<Artist> list = new ArrayList<>(artistList);
        Collections.sort(list, new ArtistComparator(MPConstants.SORT_ARTIST_BY_ALBUMS));

        if (reverse)
            Collections.reverse(list);

        return list;
    }

    public static List<Album> searchByAlbumName(List<Album> albumList, String query) {
        List<Album> filterList = new ArrayList<>();
        for (Album a : albumList) {
            if (a.title.toLowerCase().contains(query) || a.artist.toLowerCase().contains(query)) {
                filterList.add(a);
            }
        }
        return filterList;
    }

    public static List<Album> sortAlbumByName(List<Album> albumList, boolean reverse) {
        List<Album> list = new ArrayList<>(albumList);
        Collections.sort(list, new AlbumComparator(MPConstants.SORT_ALBUM_BY_TITLE));

        if (reverse)
            Collections.reverse(list);

        return list;
    }

    public static List<Album> sortAlbumBySongs(List<Album> albumList, boolean reverse) {
        List<Album> list = new ArrayList<>(albumList);
        Collections.sort(list, new AlbumComparator(MPConstants.SORT_ALBUM_BY_SONGS));

        if (reverse)
            Collections.reverse(list);

        return list;
    }

    public static List<Album> sortAlbumByDuration(List<Album> albumList, boolean reverse) {
        List<Album> list = new ArrayList<>(albumList);
        Collections.sort(list, new AlbumComparator(MPConstants.SORT_ALBUM_BY_DURATION));

        if (reverse)
            Collections.reverse(list);

        return list;
    }

    public static List<Music> sortMusic(List<Music> list, int order) {
        switch (order) {
            case MPConstants.SORT_Z_A:
                return sortMusic(list, true);
            case MPConstants.SORT_NEWEST_FIRST:
                return sortMusicByDateAdded(list, false);
            case MPConstants.SORT_OLDEST_FIRST:
                return sortMusicByDateAdded(list, true);
            default:
                return sortMusic(list, false);
        }
    }

    public static List<Album> sortAlbums(List<Album> list, int order) {
        switch (order) {
            case MPConstants.SORT_Z_A:
                return sortAlbumByName(list, true);
            case MPConstants.SORT_MOST_SONGS:
                return sortAlbumBySongs(list, false);
            case MPConstants.SORT_LEAST_SONGS:
                return sortAlbumBySongs(list, true);
            case MPConstants.SORT_LONGEST:
                return sortAlbumByDuration(list, false);
            case MPConstants.SORT_SHORTEST:
                return sortAlbumByDuration(list, true);
            default:
                return sortAlbumByName(list, false);
        }
    }

    public static List<Artist> sortArtists(List<Artist> list, int order) {
        switch (order) {
            case MPConstants.SORT_Z_A:
                return sortArtistByName(list, true);
            case MPConstants.SORT_MOST_SONGS:
                return sortArtistBySongs(list, false);
            case MPConstants.SORT_LEAST_SONGS:
                return sortArtistBySongs(list, true);
            case MPConstants.SORT_MOST_ALBUMS:
                return sortArtistByAlbums(list, false);
            case MPConstants.SORT_LEAST_ALBUMS:
                return sortArtistByAlbums(list, true);
            default:
                return sortArtistByName(list, false);
        }
    }

    public static String ifNull(String val) {
        return val == null ? "" : val;
    }

    public static class SongComparator implements Comparator<Music> {
        private final int mode;

        public SongComparator(int mode) {
            this.mode = mode;
        }

        @Override
        public int compare(Music m1, Music m2) {
            if (mode == MPConstants.SORT_MUSIC_BY_TITLE)
                return m1.title.compareToIgnoreCase(m2.title);

            else if (mode == MPConstants.SORT_MUSIC_BY_DATE_ADDED)
                return Long.compare(m2.dateAdded, m1.dateAdded);

            return 0;
        }
    }

    static class ArtistComparator implements Comparator<Artist> {
        private final int mode;

        public ArtistComparator(int mode) {
            this.mode = mode;
        }

        @Override
        public int compare(Artist a1, Artist a2) {
            if (mode == MPConstants.SORT_ARTIST_BY_NAME)
                return a1.name.compareToIgnoreCase(a2.name);

            else if (mode == MPConstants.SORT_ARTIST_BY_SONGS)
                return Integer.compare(a2.songCount, a1.songCount);

            else if (mode == MPConstants.SORT_ARTIST_BY_ALBUMS)
                return Integer.compare(a2.albumCount, a1.albumCount);

            return 0;
        }
    }

    public static class AlbumComparator implements Comparator<Album> {
        private final int mode;

        public AlbumComparator(int mode) {
            this.mode = mode;
        }

        @Override
        public int compare(Album a1, Album a2) {
            if (mode == MPConstants.SORT_ALBUM_BY_TITLE)
                return a1.title.compareToIgnoreCase(a2.title);

            else if (mode == MPConstants.SORT_ALBUM_BY_SONGS)
                return Integer.compare(a2.music.size(), a1.music.size());

            else if (mode == MPConstants.SORT_ALBUM_BY_DURATION)
                return Long.compare(a2.duration, a1.duration);

            return 0;
        }
    }
}


