package com.beatflow.musicplayer;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.graphics.Bitmap;
import android.widget.ImageView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.SeekBar;
import android.app.Dialog;
import android.view.Window;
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
import androidx.appcompat.app.AlertDialog;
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
    private MusicService musicService;
    private boolean serviceBound;
    private boolean libraryLoaded;
    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            if (!serviceBound) return;
            musicService = ((MusicService.MusicBinder) binder).getService();
            if (libraryLoaded) musicService.setSongList(songList);
            refreshPlayer();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            musicService = null;
            refreshPlayer();
        }
    };
    private FavoritesManager favoritesManager;
    private ArtworkManager artworkManager;
    private final ExecutorService artworkExecutor = Executors.newSingleThreadExecutor();
    private Future<?> artworkTask;
    private long artworkGeneration;
    private String artworkKey;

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

    private Dialog playerDialog;
    private final Handler playerHandler = new Handler(Looper.getMainLooper());
    private boolean seeking;
    private final Runnable playerTicker = new Runnable() {
        @Override public void run() {
            refreshPlayer();
            playerHandler.postDelayed(this, 500);
        }
    };

    // Current library view
    private enum LibraryView {
        SONGS,
        ALBUMS,
        ALBUM_SONGS,
        ARTISTS,
        ARTIST_SONGS,
        FAVORITES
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

        // Initialize repository and UI helpers
        musicRepository = new MusicRepository(this);
        favoritesManager = new FavoritesManager(this);
        artworkManager = new ArtworkManager(this);

        // Initialize song adapter
        songAdapter = new SongAdapter(
                this, displayedSongs);

        musicListView.setAdapter(songAdapter);

        // Refresh the Favorites view whenever a heart is toggled.
        songAdapter.setOnFavoriteChangedListener((song, isFavorite) -> {
            if (currentView == LibraryView.FAVORITES) {
                searchBar.dismissDropDown();
                setupSearchSuggestions();
                filterLibrary(searchBar.getText().toString());
            }
        });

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

        findViewById(R.id.miniPlayer).setOnClickListener(v -> openPlayer());
        songTitle.setOnClickListener(v -> openPlayer());
        artistName.setOnClickListener(v -> openPlayer());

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

        btnFavorites.setOnClickListener(v -> showFavorites());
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

    // Display saved favorite songs
    private void showFavorites() {
        currentView = LibraryView.FAVORITES;
        selectedAlbum = null;
        selectedArtist = null;
        libraryHeading.setText("Favorites");
        searchBar.setHint("Search favorites");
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
                        currentView == LibraryView.FAVORITES
                                ? selectedColor : normalColor));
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

        if (currentView == LibraryView.FAVORITES) {
            java.util.Set<String> favoriteIds = favoritesManager.getFavorites();
            ArrayList<Song> favoriteSongs = new ArrayList<>();
            for (Song song : songList) {
                if (favoriteIds.contains(String.valueOf(song.getId()))) {
                    favoriteSongs.add(song);
                }
            }
            return favoriteSongs;
        }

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

            if (currentView == LibraryView.FAVORITES) {
                emptyMessage.setText(sourceSongs.isEmpty()
                        ? "No favorites yet. Tap a heart to add songs."
                        : "No matching favorites found");
            } else {
                emptyMessage.setText(sourceSongs.isEmpty()
                        ? "No songs found"
                        : "No matching songs found");
            }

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
            libraryLoaded = true;
            if (musicService != null) musicService.setSongList(songList);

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

    private boolean requireService() {
        if (musicService != null) return true;
        Toast.makeText(this, "Music service is connecting", Toast.LENGTH_SHORT).show();
        return false;
    }

    private void playSongAt(int position) {
        if (position < 0 || position >= songList.size() || !requireService()) return;
        if (!musicService.playSongAt(position)) {
            Toast.makeText(this, "Unable to play song", Toast.LENGTH_SHORT).show();
        }
        refreshPlayer();
    }

    private void togglePlayback() {
        if (!requireService()) return;
        musicService.togglePlayback();
        refreshPlayer();
    }

    private void playNextSong() {
        if (!requireService()) return;
        musicService.playNextSong();
        refreshPlayer();
    }

    private void updatePlaybackModes() {
        if (playerDialog == null) return;
        boolean shuffleEnabled = musicService != null && musicService.isShuffleEnabled();
        MusicService.RepeatMode repeatMode = musicService == null ? MusicService.RepeatMode.OFF : musicService.getRepeatMode();
        Button shuffle = playerDialog.findViewById(R.id.btnShuffle);
        Button repeat = playerDialog.findViewById(R.id.btnRepeat);
        int active = ContextCompat.getColor(this, R.color.primary);
        int inactive = ContextCompat.getColor(this, R.color.surface);
        shuffle.setBackgroundTintList(android.content.res.ColorStateList.valueOf(shuffleEnabled ? active : inactive));
        repeat.setBackgroundTintList(android.content.res.ColorStateList.valueOf(repeatMode != MusicService.RepeatMode.OFF ? active : inactive));
        shuffle.setTextColor(ContextCompat.getColor(this, shuffleEnabled ? R.color.text_primary : R.color.text_secondary));
        repeat.setTextColor(ContextCompat.getColor(this, repeatMode != MusicService.RepeatMode.OFF ? R.color.text_primary : R.color.text_secondary));
        shuffle.setContentDescription(shuffleEnabled ? "Shuffle on" : "Shuffle off");
        repeat.setText(repeatMode == MusicService.RepeatMode.ONE ? "Repeat 1" : "Repeat");
        repeat.setContentDescription("Repeat " + repeatMode.name().toLowerCase(Locale.ROOT));
    }

    private void playPreviousSong() {
        if (!requireService()) return;
        musicService.playPreviousSong();
        refreshPlayer();
    }

    // Open a full-screen dialog controlled by MusicService.
    private void openPlayer() {
        if (musicService == null || musicService.getCurrentSong() == null) {
            Toast.makeText(this, "Select a song first", Toast.LENGTH_SHORT).show();
            return;
        }
        if (playerDialog != null && playerDialog.isShowing()) return;
        hideKeyboard();
        Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.activity_player);
        playerDialog = dialog;
        seeking = false;
        dialog.findViewById(R.id.btnClosePlayer).setOnClickListener(v -> dialog.dismiss());
        dialog.findViewById(R.id.btnPlayerPrevious).setOnClickListener(v -> { playPreviousSong(); refreshPlayer(); });
        dialog.findViewById(R.id.btnPlayerNext).setOnClickListener(v -> { playNextSong(); refreshPlayer(); });
        dialog.findViewById(R.id.btnPlayerPlayPause).setOnClickListener(v -> { togglePlayback(); refreshPlayer(); });
        dialog.findViewById(R.id.btnPlayerFavorite).setOnClickListener(v -> {
            Song song = musicService == null ? null : musicService.getCurrentSong();
            if (song == null) return;
            favoritesManager.toggleFavorite(song.getId());
            if (currentView == LibraryView.FAVORITES) {
                setupSearchSuggestions();
                filterLibrary(searchBar.getText().toString());
            } else {
                songAdapter.notifyDataSetChanged();
            }
            refreshPlayer();
        });
        SeekBar seekBar = dialog.findViewById(R.id.playerSeekBar);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) { seeking = true; }
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    TextView time = dialog.findViewById(R.id.playerCurrentTime);
                    time.setText(formatPlayerTime(progress));
                    if (!seeking && musicService != null && musicService.getCurrentSong() != null) musicService.seekTo(progress);
                }
            }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (musicService != null && musicService.getCurrentSong() != null) {
                    musicService.seekTo(Math.min(bar.getProgress(), musicService.getDuration()));
                }
                seeking = false;
                refreshPlayer();
            }
        });
        dialog.findViewById(R.id.btnShuffle).setOnClickListener(v -> {
            if (!requireService()) return;
            boolean shuffleEnabled = musicService.toggleShuffle();
            updatePlaybackModes();
            Toast.makeText(this, shuffleEnabled ? "Shuffle on" : "Shuffle off", Toast.LENGTH_SHORT).show();
        });
        dialog.findViewById(R.id.btnRepeat).setOnClickListener(v -> {
            if (!requireService()) return;
            MusicService.RepeatMode repeatMode = musicService.toggleRepeat();
            updatePlaybackModes();
            Toast.makeText(this, "Repeat " + repeatMode.name().toLowerCase(Locale.ROOT), Toast.LENGTH_SHORT).show();
        });
        updatePlaybackModes();
        dialog.findViewById(R.id.btnSleepTimer).setOnClickListener(v -> showSleepTimer());
        dialog.findViewById(R.id.btnSongInfo).setOnClickListener(v -> showSongInfo());
        dialog.setOnDismissListener(d -> {
            cancelArtworkRequest();
            playerDialog = null;
            seeking = false;
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        refreshPlayer();

    }

    // Display metadata for the currently selected song.
    private void showSongInfo() {
        Song song = musicService == null ? null : musicService.getCurrentSong();
        if (song == null) {
            Toast.makeText(this, "Select a song first", Toast.LENGTH_SHORT).show();
            return;
        }

        SongInfoManager manager = new SongInfoManager(this);
        new AlertDialog.Builder(this)
                .setTitle("Song Information")
                .setMessage(manager.getSongInfo(song))
                .setPositiveButton("Close", null)
                .show();
    }

    private void showSleepTimer() {
        if (!requireService()) return;
        final int[] minutes = {5, 10, 15, 30, 45, 60};
        String[] options = {"5 minutes", "10 minutes", "15 minutes",
                "30 minutes", "45 minutes", "60 minutes"};
        final int[] selected = {3};
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Sleep Timer")
                .setSingleChoiceItems(options, selected[0], (dialog, which) -> selected[0] = which)
                .setPositiveButton("Start Timer", (dialog, which) -> {
                    if (!requireService()) return;
                    musicService.startSleepTimer(minutes[selected[0]]);
                    updateSleepTimerButton();
                })
                .setNegativeButton("Close", null);
        if (musicService != null && musicService.isSleepTimerRunning()) {
            builder.setNeutralButton("Cancel Timer", (dialog, which) -> {
                if (musicService != null) musicService.cancelSleepTimer();
                updateSleepTimerButton();
            });
        }
        builder.show();
    }

    private void updateSleepTimerButton() {
        if (playerDialog == null) return;
        Button button = playerDialog.findViewById(R.id.btnSleepTimer);
        button.setText(musicService != null && musicService.isSleepTimerRunning()
                ? "Sleep Timer: " + musicService.getSleepTimerFormattedTime()
                : "Sleep Timer");
    }

    private void refreshPlayer() {
        Song currentSong = musicService == null ? null : musicService.getCurrentSong();
        boolean active = musicService != null && musicService.isPlaying();
        songTitle.setText(currentSong == null ? "Now Playing" : currentSong.getTitle());
        artistName.setText(currentSong == null ? "Select a song" : getArtistName(currentSong));
        btnPlayPause.setImageResource(active ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
        btnPlayPause.setContentDescription(active ? "Pause" : "Play");
        if (playerDialog == null) return;
        updatePlaybackModes();
        updateSleepTimerButton();
        Song song = musicService == null ? null : musicService.getCurrentSong();
        updatePlayerArtwork(song);
        TextView title = playerDialog.findViewById(R.id.playerSongTitle);
        TextView artist = playerDialog.findViewById(R.id.playerArtistName);
        TextView elapsed = playerDialog.findViewById(R.id.playerCurrentTime);
        TextView total = playerDialog.findViewById(R.id.playerTotalTime);
        SeekBar bar = playerDialog.findViewById(R.id.playerSeekBar);
        ImageButton play = playerDialog.findViewById(R.id.btnPlayerPlayPause);
        ImageButton heart = playerDialog.findViewById(R.id.btnPlayerFavorite);
        title.setText(song == null ? "No song selected" : song.getTitle());
        artist.setText(song == null ? "Select a song" : getArtistName(song));
        boolean playing = musicService != null && musicService.isPlaying();
        play.setImageResource(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
        play.setContentDescription(playing ? "Pause" : "Play");
        boolean favorite = song != null && favoritesManager.isFavorite(song.getId());
        heart.setEnabled(song != null);
        heart.setImageResource(favorite ? R.drawable.ic_favorite_filled : R.drawable.ic_favorite_border);
        heart.setContentDescription(favorite ? "Remove from favorites" : "Add to favorites");
        int duration = song == null ? 0 : Math.max(0, musicService.getDuration());
        bar.setEnabled(duration > 0);
        total.setText(formatPlayerTime(duration));
        if (!seeking) {
            int position = song == null ? 0 : Math.max(0, musicService.getCurrentPosition());
            bar.setMax(duration);
            bar.setProgress(Math.min(position, duration));
            elapsed.setText(formatPlayerTime(position));
        }
    }

    // Cancel obsolete requests when switching songs or closing the player.
    private void cancelArtworkRequest() {
        artworkGeneration++;
        artworkKey = null;
        if (artworkTask != null) {
            artworkTask.cancel(true);
            artworkTask = null;
        }
    }

    private void updatePlayerArtwork(Song song) {
        if (playerDialog == null || artworkExecutor.isShutdown()) return;
        String key = song == null ? "" : song.getUri().toString();
        if (key.equals(artworkKey)) return;
        cancelArtworkRequest();
        artworkKey = key;
        final long generation = artworkGeneration;
        final Dialog dialog = playerDialog;
        ImageView image = dialog.findViewById(R.id.playerArtwork);
        image.setImageTintList(android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.text_primary)));
        int padding = Math.round(85 * getResources().getDisplayMetrics().density);
        image.setPadding(padding, padding, padding, padding);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setImageResource(android.R.drawable.ic_media_play);
        if (song == null) return;

        artworkTask = artworkExecutor.submit(() -> {
            Bitmap bitmap = artworkManager.getArtwork(song);
            if (Thread.currentThread().isInterrupted()) return;
            playerHandler.post(() -> {
                if (isDestroyed() || isFinishing() || generation != artworkGeneration
                        || playerDialog != dialog || !dialog.isShowing()) return;
                Song current = musicService == null ? null : musicService.getCurrentSong();
                if (current == null || !key.equals(current.getUri().toString())) return;
                if (bitmap != null) {
                    image.setImageTintList(null);
                    image.setPadding(0, 0, 0, 0);
                    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    image.setImageBitmap(bitmap);
                }
            });
        });
    }

    private String formatPlayerTime(long milliseconds) {
        long seconds = milliseconds / 1000;
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    protected void onStart() {
        super.onStart();
        serviceBound = bindService(new Intent(this, MusicService.class),
                serviceConnection, Context.BIND_AUTO_CREATE);
        playerHandler.removeCallbacks(playerTicker);
        playerHandler.post(playerTicker);
    }

    @Override
    protected void onStop() {
        playerHandler.removeCallbacks(playerTicker);
        if (serviceBound) {
            unbindService(serviceConnection);
            serviceBound = false;
        }
        musicService = null;
        seeking = false;
        cancelArtworkRequest();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        cancelArtworkRequest();
        artworkExecutor.shutdownNow();
        playerHandler.removeCallbacksAndMessages(null);
        if (playerDialog != null) playerDialog.dismiss();
        super.onDestroy();
    }
}
