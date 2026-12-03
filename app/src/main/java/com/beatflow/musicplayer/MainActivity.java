package com.beatflow.musicplayer;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ListView;
import android.widget.GridView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ImageButton;
import android.widget.Button;
import android.widget.Filter;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int MUSIC_PERMISSION_CODE = 101;

    private MusicRepository musicRepository;
    private MusicPlayerManager musicPlayerManager;

    // Complete music library
    private ArrayList<Song> songList = new ArrayList<>();

    // Filtered songs
    private final ArrayList<Song> displayedSongs =
            new ArrayList<>();

    // Album collections
    private final ArrayList<Album> albumList =
            new ArrayList<>();

    private final ArrayList<Album> displayedAlbums =
            new ArrayList<>();

    // Artist collections
    private final ArrayList<Artist> artistList = new ArrayList<>();
    private final ArrayList<Artist> displayedArtists = new ArrayList<>();
    private ListView artistListView;
    private ArtistAdapter artistAdapter;
    private Artist selectedArtist;

    private ListView musicListView;
    private GridView albumGrid;

    private TextView emptyMessage;
    private TextView libraryHeading;

    private SongAdapter songAdapter;
    private AlbumAdapter albumAdapter;

    // Navigation buttons
    private Button btnSongs;
    private Button btnAlbums;
    private Button btnArtists;
    private Button btnFavorites;

    // Search components
    private AutoCompleteTextView searchBar;
    private ImageButton btnClearSearch;

    // Mini player components
    private TextView songTitle;
    private TextView artistName;

    private ImageButton btnPrevious;
    private ImageButton btnPlayPause;
    private ImageButton btnNext;

    private int currentSongIndex = -1;

    // Current library view
    private enum LibraryView {
        SONGS,
        ALBUMS,
        ALBUM_SONGS,
        ARTISTS,
        ARTIST_SONGS
    }

    private LibraryView currentView = LibraryView.SONGS;

    private Album selectedAlbum = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        // Handle system bars and keyboard spacing
        View root = findViewById(R.id.main);

        int leftPadding = root.getPaddingLeft();
        int topPadding = root.getPaddingTop();
        int rightPadding = root.getPaddingRight();
        int bottomPadding = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(
                root, (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());

                    Insets keyboard = insets.getInsets(
                            WindowInsetsCompat.Type.ime());

                    v.setPadding(
                            leftPadding + systemBars.left,
                            topPadding + systemBars.top,
                            rightPadding + systemBars.right,
                            bottomPadding + Math.max(
                                    systemBars.bottom,
                                    keyboard.bottom));

                    return insets;
                });

        // Prevent automatic keyboard opening
        root.setFocusableInTouchMode(true);
        root.requestFocus();

        // Initialize library components
        musicListView = findViewById(R.id.songList);
        albumGrid = findViewById(R.id.albumGrid);
        artistListView = findViewById(R.id.artistList);

        emptyMessage = findViewById(R.id.emptyMessage);
        libraryHeading = findViewById(R.id.libraryHeading);

        // Initialize search components
        searchBar = findViewById(R.id.searchBar);
        btnClearSearch = findViewById(R.id.btnClearSearch);

        // Initialize navigation buttons
        btnSongs = findViewById(R.id.btnSongs);
        btnAlbums = findViewById(R.id.btnAlbums);
        btnArtists = findViewById(R.id.btnArtists);
        btnFavorites = findViewById(R.id.btnFavorites);

        // Initialize mini player
        songTitle = findViewById(R.id.songTitle);
        artistName = findViewById(R.id.artistName);

        btnPrevious = findViewById(R.id.btnPrevious);
        btnPlayPause = findViewById(R.id.btnPlayPause);
        btnNext = findViewById(R.id.btnNext);

        // Initialize repository and player
        musicRepository = new MusicRepository(this);
        musicPlayerManager = new MusicPlayerManager(this);

        // Initialize song adapter
        songAdapter = new SongAdapter(
                this, displayedSongs);

        musicListView.setAdapter(songAdapter);

        // Initialize album adapter
        albumAdapter = new AlbumAdapter(
                this, displayedAlbums);

        albumGrid.setAdapter(albumAdapter);

        artistAdapter = new ArtistAdapter(this, displayedArtists);
        artistListView.setAdapter(artistAdapter);
        artistListView.setOnItemClickListener((parent, view, position, id) -> {
            Artist artist = artistAdapter.getItem(position);
            if (artist != null) {
                showArtistSongs(artist);
            }
        });

        // Handle song selection
        musicListView.setOnItemClickListener(
                (parent, view, position, id) -> {

                    Song selectedSong =
                            songAdapter.getItem(position);

                    if (selectedSong != null) {

                        int originalIndex =
                                songList.indexOf(selectedSong);

                        hideKeyboard();

                        playSongAt(originalIndex);
                    }
                });

        // Handle album selection
        albumGrid.setOnItemClickListener(
                (parent, view, position, id) -> {

                    Album album =
                            albumAdapter.getItem(position);

                    if (album != null) {

                        showAlbumSongs(album);
                    }
                });

        // Initialize navigation
        setupNavigation();

        // Initialize playback controls
        btnPrevious.setOnClickListener(
                v -> playPreviousSong());

        btnPlayPause.setOnClickListener(
                v -> togglePlayback());

        btnNext.setOnClickListener(
                v -> playNextSong());

        // Initialize smart search
        setupSearch();

        // Display Songs as default tab
        showSongs();

        // Check music permission
        checkMusicPermission();
    }

    // Configure navigation buttons
    private void setupNavigation() {

        btnSongs.setOnClickListener(v -> showSongs());

        btnAlbums.setOnClickListener(v -> showAlbums());

        btnArtists.setOnClickListener(v -> showArtists());

        btnFavorites.setOnClickListener(v -> {

            Toast.makeText(
                    this,
                    "Favorites feature coming soon",
                    Toast.LENGTH_SHORT).show();
        });
    }

    // Display complete music library
    private void showSongs() {

        currentView = LibraryView.SONGS;
        selectedAlbum = null;
        selectedArtist = null;

        libraryHeading.setText("Music Library");

        searchBar.setHint("Search music");

        updateNavigationButtons();

        resetSearch();
    }

    // Display albums grid
    private void showAlbums() {

        currentView = LibraryView.ALBUMS;
        selectedAlbum = null;
        selectedArtist = null;

        libraryHeading.setText("Albums");

        searchBar.setHint("Search albums");

        updateNavigationButtons();

        resetSearch();
    }

    // Display songs belonging to selected album
    private void showAlbumSongs(Album album) {

        currentView = LibraryView.ALBUM_SONGS;

        selectedAlbum = album;
        selectedArtist = null;

        libraryHeading.setText(album.getName());

        searchBar.setHint("Search in album");

        updateNavigationButtons();

        resetSearch();
    }

    // Display artists and their songs
    private void showArtists() {
        currentView = LibraryView.ARTISTS;
        selectedAlbum = null;
        selectedArtist = null;
        libraryHeading.setText("Artists");
        searchBar.setHint("Search artists");
        updateNavigationButtons();
        resetSearch();
    }

    private void showArtistSongs(Artist artist) {
        currentView = LibraryView.ARTIST_SONGS;
        selectedAlbum = null;
        selectedArtist = artist;
        libraryHeading.setText(artist.getName());
        searchBar.setHint("Search artist songs");
        updateNavigationButtons();
        resetSearch();
    }

    // Highlight selected navigation button
    private void updateNavigationButtons() {

        int selectedColor = ContextCompat.getColor(
                this, R.color.primary);

        int normalColor = ContextCompat.getColor(
                this, R.color.primary_dark);

        btnSongs.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        currentView == LibraryView.SONGS
                                ? selectedColor
                                : normalColor));

        btnAlbums.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        currentView == LibraryView.ALBUMS
                                || currentView == LibraryView.ALBUM_SONGS
                                ? selectedColor
                                : normalColor));

        btnArtists.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        currentView == LibraryView.ARTISTS
                                || currentView == LibraryView.ARTIST_SONGS
                                ? selectedColor : normalColor));

        btnFavorites.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        normalColor));
    }

    // Reset search when switching library views
    private void resetSearch() {

        searchBar.setText("", false);

        hideKeyboard();

        setupSearchSuggestions();

        filterLibrary("");
    }

    // Group songs according to album metadata
    private void buildAlbums() {

        albumList.clear();

        LinkedHashMap<String, Album> albumMap =
                new LinkedHashMap<>();

        for (Song song : songList) {

            String albumName = song.getAlbum();

            // Handle missing album information
            if (albumName == null
                    || albumName.trim().isEmpty()
                    || albumName.equalsIgnoreCase("<unknown>")
                    || albumName.equalsIgnoreCase("unknown")) {

                albumName = "Unknown Album";
            }

            albumName = albumName.trim();

            String albumKey =
                    albumName.toLowerCase(Locale.ROOT);

            Album album = albumMap.get(albumKey);

            // Create album if it does not exist
            if (album == null) {

                album = new Album(albumName);

                albumMap.put(albumKey, album);
            }

            // Add song to its album
            album.addSong(song);
        }

        albumList.addAll(albumMap.values());

        // Sort albums alphabetically
        albumList.sort(
                (first, second) ->
                        first.getName().compareToIgnoreCase(
                                second.getName()));
    }

    // Normalize missing artist metadata
    private String getArtistName(Song song) {
        String name = song.getArtist();
        if (name == null || name.trim().isEmpty()
                || name.trim().equalsIgnoreCase("<unknown>")
                || name.trim().equalsIgnoreCase("unknown")) {
            return "Unknown Artist";
        }
        return name.trim();
    }

    // Group songs by artist name
    private void buildArtists() {
        artistList.clear();
        LinkedHashMap<String, Artist> artistMap = new LinkedHashMap<>();
        for (Song song : songList) {
            String name = getArtistName(song);
            String key = name.toLowerCase(Locale.ROOT);
            Artist artist = artistMap.get(key);
            if (artist == null) {
                artist = new Artist(name);
                artistMap.put(key, artist);
            }
            artist.addSong(song);
        }
        artistList.addAll(artistMap.values());
        artistList.sort((first, second) ->
                first.getName().compareToIgnoreCase(second.getName()));
    }

    // Configure smart search
    private void setupSearch() {

        searchBar.setThreshold(1);

        searchBar.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count) {

                filterLibrary(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Handle suggestion selection
        searchBar.setOnItemClickListener(
                (parent, view, position, id) -> {

                    Object item =
                            parent.getItemAtPosition(position);

                    if (item != null) {

                        String suggestion = item.toString();

                        searchBar.setText(suggestion, false);

                        searchBar.setSelection(
                                suggestion.length());

                        filterLibrary(suggestion);

                        hideKeyboard();
                    }
                });

        // Handle keyboard Search, Done and Enter
        searchBar.setOnEditorActionListener(
                (v, actionId, event) -> {

                    boolean enterPressed =
                            event != null
                                    && event.getKeyCode()
                                    == KeyEvent.KEYCODE_ENTER
                                    && event.getAction()
                                    == KeyEvent.ACTION_DOWN;

                    if (actionId == EditorInfo.IME_ACTION_SEARCH
                            || actionId == EditorInfo.IME_ACTION_DONE
                            || enterPressed) {

                        filterLibrary(
                                searchBar.getText().toString());

                        hideKeyboard();

                        return true;
                    }

                    return false;
                });

        // Clear search
        btnClearSearch.setOnClickListener(v -> {

            searchBar.setText("", false);

            filterLibrary("");

            hideKeyboard();
        });
    }

    // Hide keyboard
    private void hideKeyboard() {

        searchBar.dismissDropDown();

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(
                        getWindow(), searchBar);

        controller.hide(WindowInsetsCompat.Type.ime());

        searchBar.clearFocus();

        View root = findViewById(R.id.main);

        root.requestFocus();
    }

    // Get songs belonging to current library view
    private ArrayList<Song> getCurrentSongs() {

        if (currentView == LibraryView.ALBUM_SONGS
                && selectedAlbum != null) {

            return selectedAlbum.getSongs();
        }

        if (currentView == LibraryView.ARTIST_SONGS
                && selectedArtist != null) {
            return selectedArtist.getSongs();
        }
        return songList;
    }

    // Generate context-aware search suggestions
    private void setupSearchSuggestions() {

        LinkedHashSet<String> uniqueSuggestions =
                new LinkedHashSet<>();

        // Album name suggestions
        if (currentView == LibraryView.ALBUMS) {

            for (Album album : albumList) {

                uniqueSuggestions.add(album.getName());
            }

        } else if (currentView == LibraryView.ARTISTS) {
            for (Artist artist : artistList) {
                uniqueSuggestions.add(artist.getName());
            }
        } else {

            // Song title and artist suggestions
            for (Song song : getCurrentSongs()) {

                String title = song.getTitle();
                String artist = getArtistName(song);

                if (title != null
                        && !title.trim().isEmpty()) {

                    uniqueSuggestions.add(title);
                }

                if (artist != null
                        && !artist.trim().isEmpty()
                        && !artist.equalsIgnoreCase("<unknown>")
                        && !artist.equalsIgnoreCase("Unknown Artist")) {

                    uniqueSuggestions.add(artist);
                }
            }
        }

        final ArrayList<String> allSuggestions =
                new ArrayList<>(uniqueSuggestions);

        ArrayAdapter<String> suggestionAdapter =
                new ArrayAdapter<String>(
                        this,
                        android.R.layout.simple_dropdown_item_1line,
                        new ArrayList<>(allSuggestions)) {

                    @Override
                    public View getView(
                            int position,
                            View convertView,
                            ViewGroup parent) {

                        View view = super.getView(
                                position, convertView, parent);

                        if (view instanceof TextView) {

                            ((TextView) view).setTextColor(
                                    ContextCompat.getColor(
                                            MainActivity.this,
                                            R.color.text_primary));
                        }

                        return view;
                    }

                    private final Filter suggestionFilter =
                            new Filter() {

                                @Override
                                protected FilterResults performFiltering(
                                        CharSequence constraint) {

                                    ArrayList<String> matches =
                                            new ArrayList<>();

                                    String query = constraint == null
                                            ? ""
                                            : constraint.toString()
                                            .trim()
                                            .toLowerCase(Locale.ROOT);

                                    if (!query.isEmpty()) {

                                        for (String suggestion :
                                                allSuggestions) {

                                            if (suggestion
                                                    .toLowerCase(Locale.ROOT)
                                                    .contains(query)) {

                                                matches.add(suggestion);
                                            }
                                        }
                                    }

                                    FilterResults results =
                                            new FilterResults();

                                    results.values = matches;
                                    results.count = matches.size();

                                    return results;
                                }

                                @Override
                                protected void publishResults(
                                        CharSequence constraint,
                                        FilterResults results) {

                                    setNotifyOnChange(false);

                                    clear();

                                    if (results.values != null) {

                                        ArrayList<?> matches =
                                                (ArrayList<?>) results.values;

                                        for (Object match : matches) {

                                            add(match.toString());
                                        }
                                    }

                                    notifyDataSetChanged();
                                }
                            };

                    @Override
                    public Filter getFilter() {

                        return suggestionFilter;
                    }
                };

        searchBar.setAdapter(suggestionAdapter);
    }

    // Filter current library view
    private void filterLibrary(String query) {

        if (currentView == LibraryView.ALBUMS) {

            filterAlbums(query);

        } else if (currentView == LibraryView.ARTISTS) {
            filterArtists(query);
        } else {

            filterSongs(query);
        }
    }

    // Filter albums by name
    private void filterAlbums(String query) {

        String searchText = query.trim()
                .toLowerCase(Locale.ROOT);

        displayedAlbums.clear();

        for (Album album : albumList) {

            if (album.getName()
                    .toLowerCase(Locale.ROOT)
                    .contains(searchText)) {

                displayedAlbums.add(album);
            }
        }

        albumAdapter.notifyDataSetChanged();
        artistListView.setVisibility(View.GONE);

        musicListView.setVisibility(View.GONE);

        if (displayedAlbums.isEmpty()) {

            albumGrid.setVisibility(View.GONE);

            emptyMessage.setVisibility(View.VISIBLE);

            emptyMessage.setText(
                    albumList.isEmpty()
                            ? "No albums found"
                            : "No matching albums found");

        } else {

            emptyMessage.setVisibility(View.GONE);

            albumGrid.setVisibility(View.VISIBLE);
        }
    }

    // Filter artists by name
    private void filterArtists(String query) {
        String searchText = query.trim().toLowerCase(Locale.ROOT);
        displayedArtists.clear();
        for (Artist artist : artistList) {
            if (artist.getName().toLowerCase(Locale.ROOT).contains(searchText)) {
                displayedArtists.add(artist);
            }
        }
        artistAdapter.notifyDataSetChanged();
        musicListView.setVisibility(View.GONE);
        albumGrid.setVisibility(View.GONE);
        boolean empty = displayedArtists.isEmpty();
        artistListView.setVisibility(empty ? View.GONE : View.VISIBLE);
        emptyMessage.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            emptyMessage.setText(artistList.isEmpty()
                    ? "No artists found" : "No matching artists found");
        }
    }

    // Filter songs by title or artist
    private void filterSongs(String query) {

        String searchText = query.trim()
                .toLowerCase(Locale.ROOT);

        displayedSongs.clear();

        ArrayList<Song> sourceSongs = getCurrentSongs();

        for (Song song : sourceSongs) {

            String title = song.getTitle() == null
                    ? ""
                    : song.getTitle().toLowerCase(Locale.ROOT);

            String artist = getArtistName(song).toLowerCase(Locale.ROOT);

            if (title.contains(searchText)
                    || artist.contains(searchText)) {

                displayedSongs.add(song);
            }
        }

        songAdapter.notifyDataSetChanged();
        artistListView.setVisibility(View.GONE);

        albumGrid.setVisibility(View.GONE);

        if (displayedSongs.isEmpty()) {

            musicListView.setVisibility(View.GONE);

            emptyMessage.setVisibility(View.VISIBLE);

            emptyMessage.setText(
                    sourceSongs.isEmpty()
                            ? "No songs found"
                            : "No matching songs found");

        } else {

            emptyMessage.setVisibility(View.GONE);

            musicListView.setVisibility(View.VISIBLE);
        }
    }

    // Check music access permission
    private void checkMusicPermission() {

        String permission;

        if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU) {

            permission = Manifest.permission.READ_MEDIA_AUDIO;

        } else {

            permission = Manifest.permission.READ_EXTERNAL_STORAGE;
        }

        if (ContextCompat.checkSelfPermission(this, permission)
                != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{permission},
                    MUSIC_PERMISSION_CODE);

        } else {

            loadSongs();
        }
    }

    // Handle permission response
    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode, permissions, grantResults);

        if (requestCode == MUSIC_PERMISSION_CODE) {

            if (grantResults.length > 0
                    && grantResults[0]
                    == PackageManager.PERMISSION_GRANTED) {

                Toast.makeText(
                        this,
                        "Music access granted",
                        Toast.LENGTH_SHORT).show();

                loadSongs();

            } else {

                Toast.makeText(
                        this,
                        "Music access denied",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    // Retrieve music from device storage
    private void loadSongs() {

        try {

            songList = musicRepository.getAllSongs();

            // Group songs into albums
            buildAlbums();
            buildArtists();

            // Generate search suggestions
            setupSearchSuggestions();

            // Refresh current library
            filterLibrary(
                    searchBar.getText().toString());

            Toast.makeText(
                    this,
                    songList.size() + " songs found",
                    Toast.LENGTH_SHORT).show();

        } catch (SecurityException e) {

            Toast.makeText(
                    this,
                    "Unable to access music files",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // Play selected song
    private void playSongAt(int position) {

        if (position < 0 || position >= songList.size()) {

            return;
        }

        Song selectedSong = songList.get(position);

        if (musicPlayerManager.playSong(selectedSong)) {

            currentSongIndex = position;

            songTitle.setText(selectedSong.getTitle());

            artistName.setText(getArtistName(selectedSong));

            btnPlayPause.setImageResource(
                    android.R.drawable.ic_media_pause);

            // Automatically play next song
            musicPlayerManager.setOnCompletionListener(
                    mp -> playNextSong());

        } else {

            currentSongIndex = -1;

            songTitle.setText("Now Playing");

            artistName.setText("Select a song");

            btnPlayPause.setImageResource(
                    android.R.drawable.ic_media_play);

            Toast.makeText(
                    this,
                    "Unable to play song",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // Pause or resume playback
    private void togglePlayback() {

        if (songList.isEmpty()) {

            return;
        }

        if (currentSongIndex == -1) {

            playSongAt(0);

            return;
        }

        if (musicPlayerManager.isPlaying()) {

            musicPlayerManager.pause();

            btnPlayPause.setImageResource(
                    android.R.drawable.ic_media_play);

        } else {

            musicPlayerManager.resume();

            btnPlayPause.setImageResource(
                    android.R.drawable.ic_media_pause);
        }
    }

    // Play next song
    private void playNextSong() {

        if (songList.isEmpty()) {

            return;
        }

        int nextIndex =
                (currentSongIndex + 1) % songList.size();

        playSongAt(nextIndex);
    }

    // Play previous song
    private void playPreviousSong() {

        if (songList.isEmpty()) {

            return;
        }

        if (currentSongIndex == -1) {

            playSongAt(songList.size() - 1);

            return;
        }

        int previousIndex =
                (currentSongIndex - 1 + songList.size())
                        % songList.size();

        playSongAt(previousIndex);
    }

    // Release resources
    @Override
    protected void onDestroy() {

        if (musicPlayerManager != null) {

            musicPlayerManager.release();
        }

        super.onDestroy();
    }
}
