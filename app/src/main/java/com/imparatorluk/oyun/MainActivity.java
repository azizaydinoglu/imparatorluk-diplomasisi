package com.imparatorluk.oyun;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.imparatorluk.oyun.EmpireModels.Order;
import com.imparatorluk.oyun.EmpireModels.Player;
import com.imparatorluk.oyun.EmpireModels.RegionState;
import com.imparatorluk.oyun.EmpireModels.RoomSnapshot;
import com.imparatorluk.oyun.EmpireModels.RoomState;
import com.imparatorluk.oyun.EmpireModels.SubmittedTurn;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Imparatorluk Diplomasisi - Ana Aktivite.
 * Yetiskinler icin %0 sans, %100 es zamanli strateji & diplomasi, elenme yok,
 * 8/12/16/20 tur secici, canli bolge istihbarati, adim adim yonlendirme ve strateji rehberi.
 */
public class MainActivity extends AppCompatActivity {

    private static final long POLL_INTERVAL_MS = 900;

    // Paneller
    private View panelHome, panelGuide, panelLobby, panelGame, panelGameOver;
    private String activeBasePanel = "HOME";
    private boolean showingGuide = false;

    // Giris
    private EditText etPlayerName, etRoomCode;
    private TextView tvHomeStatus, tvSelectedHouseName;
    private LinearLayout layoutHousesRow1, layoutHousesRow2;
    private Button btnMusicHome, btnMuteHome, btnMusicGame, btnMuteGame;
    private final Button[] houseButtons = new Button[EmpireModels.HOUSE_EMBLEMS.length];
    private int selectedHouseIndex = 0;

    // Lobi
    private TextView tvLobbyCode, tvLobbyCount, tvLobbyWaiting, tvRoundSettingLabel;
    private Button btnStartGame, btnRound8, btnRound12, btnRound16, btnRound20;
    private LinearLayout layoutLobbyPlayers;
    private int hostChosenRounds = 12;

    // Oyun
    private TextView tvHeadline, tvCoachTip, tvRegionIntel, tvWaitStatus;
    private EmpireMapView empireMapView;
    private LinearLayout panelOrderControls, layoutRightFeed;
    private Button btnHostForce, btnLockOrders, btnNextRound;

    // Podyum
    private LinearLayout layoutPodiumList;
    private Button btnPlayAgain;

    // Ag & Durum
    private FirebaseClient firebase;
    private ImperialAudioEngine audio;
    private final Handler pollHandler = new Handler(Looper.getMainLooper());

    private String myPlayerId;
    private String currentRoomCode = null;
    private boolean isHost = false;
    private boolean pollingActive = false;
    private boolean pollInFlight = false;
    private boolean hostWriteInFlight = false;

    private RoomSnapshot latestSnapshot = null;
    private int selectedRegionId = -1;
    private String pendingOrderMode = ""; // "", "ATTACK", "SUPPORT"
    private final Map<Integer, Order> draftOrders = new HashMap<>();
    private int lastPlanningStep = -1;
    private int lastSubmittedStep = -1;
    private int lastSoundStep = -1;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!pollingActive || currentRoomCode == null) return;
            fetchRoomSnapshot();
            pollHandler.postDelayed(this, POLL_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);

        myPlayerId = FirebaseConfig.getOrCreatePlayerId(this);
        firebase = new FirebaseClient(FirebaseConfig.getBaseUrl());
        audio = new ImperialAudioEngine();

        bindViews();
        setupHousePicker();
        setupListeners();

        etPlayerName.setText(FirebaseConfig.getSavedName(this));
        selectHouse(FirebaseConfig.getSavedHouseIndex(this));
        showBasePanel("HOME");
    }

    private void bindViews() {
        panelHome = findViewById(R.id.panelHome);
        panelGuide = findViewById(R.id.panelGuide);
        panelLobby = findViewById(R.id.panelLobby);
        panelGame = findViewById(R.id.panelGame);
        panelGameOver = findViewById(R.id.panelGameOver);

        etPlayerName = findViewById(R.id.etPlayerName);
        etRoomCode = findViewById(R.id.etRoomCode);
        tvHomeStatus = findViewById(R.id.tvHomeStatus);
        tvSelectedHouseName = findViewById(R.id.tvSelectedHouseName);
        layoutHousesRow1 = findViewById(R.id.layoutHousesRow1);
        layoutHousesRow2 = findViewById(R.id.layoutHousesRow2);
        btnMusicHome = findViewById(R.id.btnMusicHome);
        btnMuteHome = findViewById(R.id.btnMuteHome);
        btnMusicGame = findViewById(R.id.btnMusicGame);
        btnMuteGame = findViewById(R.id.btnMuteGame);

        tvLobbyCode = findViewById(R.id.tvLobbyCode);
        tvLobbyCount = findViewById(R.id.tvLobbyCount);
        tvLobbyWaiting = findViewById(R.id.tvLobbyWaiting);
        tvRoundSettingLabel = findViewById(R.id.tvRoundSettingLabel);
        btnStartGame = findViewById(R.id.btnStartGame);
        btnRound8 = findViewById(R.id.btnRound8);
        btnRound12 = findViewById(R.id.btnRound12);
        btnRound16 = findViewById(R.id.btnRound16);
        btnRound20 = findViewById(R.id.btnRound20);
        layoutLobbyPlayers = findViewById(R.id.layoutLobbyPlayers);

        tvHeadline = findViewById(R.id.tvHeadline);
        tvCoachTip = findViewById(R.id.tvCoachTip);
        tvRegionIntel = findViewById(R.id.tvRegionIntel);
        tvWaitStatus = findViewById(R.id.tvWaitStatus);
        empireMapView = findViewById(R.id.empireMapView);
        panelOrderControls = findViewById(R.id.panelOrderControls);
        layoutRightFeed = findViewById(R.id.layoutRightFeed);
        btnHostForce = findViewById(R.id.btnHostForce);
        btnLockOrders = findViewById(R.id.btnLockOrders);
        btnNextRound = findViewById(R.id.btnNextRound);

        layoutPodiumList = findViewById(R.id.layoutPodiumList);
        btnPlayAgain = findViewById(R.id.btnPlayAgain);
    }

    private void setupHousePicker() {
        layoutHousesRow1.removeAllViews();
        layoutHousesRow2.removeAllViews();
        for (int i = 0; i < EmpireModels.HOUSE_EMBLEMS.length; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(EmpireModels.HOUSE_EMBLEMS[i]);
            b.setTextSize(24f);
            b.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            lp.setMargins(dp(4), dp(2), dp(4), dp(2));
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { audio.playClick(); selectHouse(idx); }
            });
            houseButtons[i] = b;
            if (i < 4) layoutHousesRow1.addView(b);
            else layoutHousesRow2.addView(b);
        }
    }

    private void selectHouse(int idx) {
        if (idx < 0 || idx >= EmpireModels.HOUSE_EMBLEMS.length) idx = 0;
        selectedHouseIndex = idx;
        FirebaseConfig.saveHouseIndex(this, idx);
        tvSelectedHouseName.setText("Seçili Hanedan: " + EmpireModels.HOUSE_EMBLEMS[idx] + " " + EmpireModels.HOUSE_NAMES[idx]);
        for (int i = 0; i < houseButtons.length; i++) {
            houseButtons[i].setBackgroundResource(
                    i == selectedHouseIndex ? R.drawable.bg_panel_brass : R.drawable.bg_pill);
        }
    }

    private void setupListeners() {
        // Rehber ac/kapa
        View.OnClickListener openGuide = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.playClick();
                showingGuide = true;
                updateVisiblePanels();
            }
        };
        findViewById(R.id.btnGuideHome).setOnClickListener(openGuide);
        findViewById(R.id.btnGuideLobby).setOnClickListener(openGuide);
        findViewById(R.id.btnGuideGame).setOnClickListener(openGuide);

        findViewById(R.id.btnCloseGuide).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.playClick();
                showingGuide = false;
                updateVisiblePanels();
            }
        });

        // Ses & Muzik
        View.OnClickListener muteToggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.toggleSfx();
                String ic = audio.isSfxMuted() ? "\uD83D\uDD07" : "\uD83D\uDD0A";
                btnMuteHome.setText(ic);
                btnMuteGame.setText(ic);
            }
        };
        btnMuteHome.setOnClickListener(muteToggle);
        btnMuteGame.setOnClickListener(muteToggle);

        View.OnClickListener musicToggle = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.toggleMusic();
                boolean on = audio.isMusicPlaying();
                btnMusicHome.setText(on ? "\uD83C\uDFB5 Müzik: Açık" : "\uD83C\uDFB5 Müzik: Kapalı");
                btnMusicGame.setBackgroundResource(on ? R.drawable.bg_btn_emerald : R.drawable.bg_pill);
            }
        };
        btnMusicHome.setOnClickListener(musicToggle);
        btnMusicGame.setOnClickListener(musicToggle);

        // Oda & Lobi
        findViewById(R.id.btnCreateRoom).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); createRoom(); }
        });
        findViewById(R.id.btnJoinRoom).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); joinRoom(); }
        });
        findViewById(R.id.btnLeaveLobby).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); leaveRoomToHome(); }
        });
        findViewById(R.id.btnLeaveGame).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); confirmLeaveGame(); }
        });
        findViewById(R.id.btnBackHome).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); leaveRoomToHome(); }
        });
        btnStartGame.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playWarHorn(); hostStartGame(); }
        });
        btnPlayAgain.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playWarHorn(); hostStartGame(); }
        });

        // Tur sayisi secimi (8, 12, 16, 20)
        btnRound8.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hostSetMaxRounds(8); } });
        btnRound12.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hostSetMaxRounds(12); } });
        btnRound16.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hostSetMaxRounds(16); } });
        btnRound20.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hostSetMaxRounds(20); } });

        // Harita dokunma
        empireMapView.setOnRegionTapListener(new EmpireMapView.OnRegionTapListener() {
            @Override
            public void onRegionTapped(int regionId) {
                handleMapRegionTap(regionId);
            }
        });

        // 4 Emir butonu
        findViewById(R.id.btnOrderAttack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.playClick();
                if (selectedRegionId >= 0) {
                    pendingOrderMode = "ATTACK";
                    refreshInteractiveViews();
                }
            }
        });
        findViewById(R.id.btnOrderSupport).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                audio.playClick();
                if (selectedRegionId >= 0) {
                    pendingOrderMode = "SUPPORT";
                    refreshInteractiveViews();
                }
            }
        });
        findViewById(R.id.btnOrderDefend).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedRegionId >= 0) {
                    audio.playOrderSet();
                    pendingOrderMode = "";
                    draftOrders.put(selectedRegionId, new Order(selectedRegionId, myPlayerId, "DEFEND", -1));
                    refreshInteractiveViews();
                }
            }
        });
        findViewById(R.id.btnOrderProduce).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedRegionId >= 0) {
                    audio.playOrderSet();
                    pendingOrderMode = "";
                    draftOrders.put(selectedRegionId, new Order(selectedRegionId, myPlayerId, "PRODUCE", -1));
                    refreshInteractiveViews();
                }
            }
        });

        btnLockOrders.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { submitMyTurnOrders(); }
        });
        btnNextRound.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); hostAdvanceRound(); }
        });
        btnHostForce.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { audio.playClick(); hostForceAdvance(); }
        });
    }

    private String roomPath(String code) {
        return FirebaseConfig.ROOT_NODE + "/" + code;
    }

    private boolean validateName() {
        String name = etPlayerName.getText().toString().trim();
        if (name.isEmpty()) {
            tvHomeStatus.setText("Lütfen önce komutan adını yaz!");
            return false;
        }
        FirebaseConfig.saveName(this, name);
        return true;
    }

    private Player buildSelfPlayer() {
        Player p = new Player();
        p.id = myPlayerId;
        p.name = etPlayerName.getText().toString().trim();
        p.houseIndex = selectedHouseIndex;
        p.joinedAt = System.currentTimeMillis();
        return p;
    }

    private void createRoom() {
        if (!validateName()) return;
        final String code = String.format(Locale.US, "%04d", 1000 + new Random().nextInt(9000));
        tvHomeStatus.setText("Konsey kuruluyor (" + code + ")...");

        try {
            RoomState lobby = EmpireEngine.createLobby(myPlayerId, hostChosenRounds);
            Player hostP = buildSelfPlayer();

            JSONObject root = new JSONObject();
            root.put("state", lobby.toJson());
            JSONObject lp = new JSONObject();
            lp.put(myPlayerId, hostP.toJson());
            root.put("lobbyPlayers", lp);

            firebase.put(roomPath(code), root.toString(), new FirebaseClient.SimpleCallback() {
                @Override public void onSuccess() { enterRoom(code, true); }
                @Override public void onError(String message) { tvHomeStatus.setText("Konsey kurulamadı: " + message); }
            });
        } catch (Exception e) {
            tvHomeStatus.setText("Hata: " + e.getMessage());
        }
    }

    private void joinRoom() {
        if (!validateName()) return;
        final String code = etRoomCode.getText().toString().trim();
        if (code.length() != 4) {
            tvHomeStatus.setText("Lütfen 4 haneli konsey kodunu gir!");
            return;
        }
        tvHomeStatus.setText("Konsey aranıyor (" + code + ")...");

        firebase.get(roomPath(code) + "/state", new FirebaseClient.DataCallback() {
            @Override
            public void onSuccess(String jsonBody) {
                if (jsonBody == null || "null".equals(jsonBody.trim())) {
                    tvHomeStatus.setText("Bu kodla bir konsey bulunamadı (" + code + ")!");
                    return;
                }
                try {
                    RoomState existing = RoomState.fromJson(new JSONObject(jsonBody));
                    boolean alreadyIn = existing.players.containsKey(myPlayerId);
                    boolean inLobby = "LOBBY".equals(existing.phase);
                    if (!inLobby && !alreadyIn) {
                        tvHomeStatus.setText("Bu konseyde savaş zaten başlamış!");
                        return;
                    }
                    final boolean amHost = myPlayerId.equals(existing.hostId);
                    if (alreadyIn) {
                        enterRoom(code, amHost);
                        return;
                    }
                    Player me = buildSelfPlayer();
                    firebase.put(roomPath(code) + "/lobbyPlayers/" + myPlayerId, me.toJson().toString(),
                            new FirebaseClient.SimpleCallback() {
                                @Override public void onSuccess() { enterRoom(code, amHost); }
                                @Override public void onError(String msg) { tvHomeStatus.setText("Katılınamadı: " + msg); }
                            });
                } catch (Exception e) {
                    tvHomeStatus.setText("Veri okunamadı: " + e.getMessage());
                }
            }

            @Override
            public void onError(String message) {
                tvHomeStatus.setText("Bağlantı hatası: " + message);
            }
        });
    }

    private void enterRoom(String code, boolean asHost) {
        currentRoomCode = code;
        isHost = asHost;
        selectedRegionId = -1;
        pendingOrderMode = "";
        draftOrders.clear();
        lastPlanningStep = -1;
        lastSubmittedStep = -1;
        lastSoundStep = -1;
        tvHomeStatus.setText("");
        showBasePanel("LOBBY");
        startPolling();
    }

    private void startPolling() {
        pollingActive = true;
        pollHandler.removeCallbacks(pollRunnable);
        pollHandler.post(pollRunnable);
    }

    private void stopPolling() {
        pollingActive = false;
        pollHandler.removeCallbacks(pollRunnable);
    }

    private void fetchRoomSnapshot() {
        if (pollInFlight || currentRoomCode == null) return;
        pollInFlight = true;
        firebase.get(roomPath(currentRoomCode), new FirebaseClient.DataCallback() {
            @Override
            public void onSuccess(String jsonBody) {
                pollInFlight = false;
                if (!pollingActive || jsonBody == null || "null".equals(jsonBody.trim())) return;
                try {
                    RoomSnapshot snap = RoomSnapshot.fromJson(new JSONObject(jsonBody));
                    if (snap.state == null) return;
                    latestSnapshot = snap;
                    isHost = myPlayerId.equals(snap.state.hostId);
                    if (isHost) processHostRules(snap);
                    renderSnapshot(snap);
                } catch (Exception ignored) {
                }
            }

            @Override
            public void onError(String message) {
                pollInFlight = false;
            }
        });
    }

    // ==================== HOST YONETIMI ====================

    private void hostSetMaxRounds(int rounds) {
        if (!isHost || latestSnapshot == null) return;
        audio.playClick();
        hostChosenRounds = rounds;
        RoomState s = latestSnapshot.state;
        s.maxRounds = rounds;
        pushHostState(s);
        renderLobby(latestSnapshot);
    }

    private void processHostRules(RoomSnapshot snap) {
        if (hostWriteInFlight) return;
        RoomState s = snap.state;
        if ("PLANNING".equals(s.phase) && EmpireEngine.allSubmitted(s, snap.submissions)) {
            EmpireEngine.resolveTurn(s, snap.submissions);
            pushHostState(s);
        }
    }

    private void pushHostState(RoomState state) {
        if (currentRoomCode == null) return;
        hostWriteInFlight = true;
        try {
            firebase.put(roomPath(currentRoomCode) + "/state", state.toJson().toString(),
                    new FirebaseClient.SimpleCallback() {
                        @Override public void onSuccess() { hostWriteInFlight = false; }
                        @Override public void onError(String message) { hostWriteInFlight = false; }
                    });
        } catch (Exception e) {
            hostWriteInFlight = false;
        }
    }

    private void hostStartGame() {
        if (!isHost || latestSnapshot == null) return;
        Map<String, Player> src = !latestSnapshot.lobbyPlayers.isEmpty()
                ? latestSnapshot.lobbyPlayers
                : latestSnapshot.state.players;
        if (src.size() < 2) {
            Toast.makeText(this, "Başlamak için en az 2 hanedan gerekli!", Toast.LENGTH_SHORT).show();
            return;
        }
        RoomState s = latestSnapshot.state;
        EmpireEngine.startNewGame(s, src, hostChosenRounds);
        firebase.delete(roomPath(currentRoomCode) + "/submissions", null);
        pushHostState(s);
    }

    private void hostAdvanceRound() {
        if (!isHost || latestSnapshot == null || hostWriteInFlight) return;
        RoomState s = latestSnapshot.state;
        if (!"RESOLVE".equals(s.phase)) return;
        EmpireEngine.advanceNextRound(s);
        pushHostState(s);
    }

    private void hostForceAdvance() {
        if (!isHost || latestSnapshot == null || hostWriteInFlight) return;
        RoomState s = latestSnapshot.state;
        if ("PLANNING".equals(s.phase)) {
            EmpireEngine.resolveTurn(s, latestSnapshot.submissions);
            pushHostState(s);
        } else if ("RESOLVE".equals(s.phase)) {
            EmpireEngine.advanceNextRound(s);
            pushHostState(s);
        }
    }

    // ==================== HARITA & EMIR ETKILESIMI ====================

    private void handleMapRegionTap(int regionId) {
        if (latestSnapshot == null || latestSnapshot.state == null) return;
        RoomState s = latestSnapshot.state;
        boolean lockedAlready = (lastSubmittedStep == s.step);

        // Eger ATTACK veya SUPPORT hedefi seciliyorsa!
        if ("PLANNING".equals(s.phase) && !lockedAlready
                && !pendingOrderMode.isEmpty() && selectedRegionId >= 0) {
            if (EmpireModels.areNeighbors(selectedRegionId, regionId)) {
                audio.playOrderSet();
                draftOrders.put(selectedRegionId,
                        new Order(selectedRegionId, myPlayerId, pendingOrderMode, regionId));
                pendingOrderMode = "";
                refreshInteractiveViews();
                return;
            } else {
                Toast.makeText(this, "Sadece parlayan komşu bölgelere hedef seçebilirsin!", Toast.LENGTH_SHORT).show();
                pendingOrderMode = "";
            }
        }

        audio.playClick();
        selectedRegionId = regionId;
        pendingOrderMode = "";
        refreshInteractiveViews();
    }

    private void submitMyTurnOrders() {
        if (latestSnapshot == null || currentRoomCode == null) return;
        RoomState s = latestSnapshot.state;
        if (!"PLANNING".equals(s.phase) || lastSubmittedStep == s.step) return;

        lastSubmittedStep = s.step;
        pendingOrderMode = "";
        audio.playLock();

        SubmittedTurn st = new SubmittedTurn();
        st.step = s.step;
        for (RegionState r : s.regions) {
            if (myPlayerId.equals(r.ownerId)) {
                Order o = draftOrders.get(r.id);
                if (o == null) o = new Order(r.id, myPlayerId, "DEFEND", -1);
                st.orders.add(o);
            }
        }

        try {
            firebase.put(roomPath(currentRoomCode) + "/submissions/" + myPlayerId, st.toJson().toString(), null);
        } catch (Exception ignored) {
        }
        refreshInteractiveViews();
    }

    // ==================== EKRAN GUNCELLEME ====================

    private void renderSnapshot(RoomSnapshot snap) {
        RoomState s = snap.state;
        triggerSoundsForState(s);

        if ("LOBBY".equals(s.phase)) {
            showBasePanel("LOBBY");
            renderLobby(snap);
        } else if ("GAME_OVER".equals(s.phase)) {
            showBasePanel("GAME_OVER");
            renderGameOver(s);
        } else {
            showBasePanel("GAME");
            if ("PLANNING".equals(s.phase) && lastPlanningStep != s.step) {
                lastPlanningStep = s.step;
                draftOrders.clear();
                pendingOrderMode = "";
                // Yeni tur baslayinca oyuncunun baskentini otomatik sec ki hemen bilgi gorsun!
                Player me = s.players.get(myPlayerId);
                if (me != null) selectedRegionId = me.capitalRegionId;
            }
            refreshInteractiveViews();
        }
    }

    private void triggerSoundsForState(RoomState s) {
        if (s.step == lastSoundStep) return;
        lastSoundStep = s.step;
        if ("GAME_OVER".equals(s.phase)) audio.playVictory();
        else if ("RESOLVE".equals(s.phase)) audio.playConquest();
        else if ("PLANNING".equals(s.phase) && s.round > 1) audio.playWarHorn();
    }

    private void renderLobby(RoomSnapshot snap) {
        tvLobbyCode.setText("KONSEY KODU: " + currentRoomCode);
        int count = snap.lobbyPlayers.size();
        tvLobbyCount.setText(count + "/7 Hanedan");

        int curMax = snap.state.maxRounds;
        hostChosenRounds = curMax;
        tvRoundSettingLabel.setText("Oyun Süresi: " + curMax + " Tur"
                + (curMax == 8 ? " (~20 dk)" : (curMax == 12 ? " (~30 dk)" : (curMax == 16 ? " (~40 dk)" : " (Epik)"))));

        int[] opts = new int[]{8, 12, 16, 20};
        Button[] btns = new Button[]{btnRound8, btnRound12, btnRound16, btnRound20};
        for (int i = 0; i < opts.length; i++) {
            btns[i].setVisibility(isHost ? View.VISIBLE : View.GONE);
            btns[i].setBackgroundResource(curMax == opts[i] ? R.drawable.bg_btn_emerald : R.drawable.bg_pill);
        }

        layoutLobbyPlayers.removeAllViews();
        int idx = 1;
        for (Player p : snap.lobbyPlayers.values()) {
            TextView tv = new TextView(this);
            String hostTag = p.id.equals(snap.state.hostId) ? "  (Konsey Lideri)" : "";
            tv.setText(idx + ".  " + p.getEmblem() + "  " + p.name
                    + " — " + EmpireModels.HOUSE_NAMES[Math.abs(p.houseIndex) % EmpireModels.HOUSE_NAMES.length] + hostTag);
            tv.setTextSize(19f);
            tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tv.setBackgroundResource(R.drawable.bg_pill);
            tv.setPadding(dp(14), dp(10), dp(14), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(7));
            tv.setLayoutParams(lp);
            layoutLobbyPlayers.addView(tv);
            idx++;
        }

        if (isHost) {
            btnStartGame.setVisibility(View.VISIBLE);
            tvLobbyWaiting.setVisibility(View.GONE);
            btnStartGame.setText("\uD83D\uDC51 SAVAŞI BAŞLAT (" + count + " Hanedan • " + curMax + " Tur)");
        } else {
            btnStartGame.setVisibility(View.GONE);
            tvLobbyWaiting.setVisibility(View.VISIBLE);
        }
    }

    private void refreshInteractiveViews() {
        if (latestSnapshot == null || latestSnapshot.state == null) return;
        RoomState s = latestSnapshot.state;
        tvHeadline.setText(s.headline);
        btnHostForce.setVisibility(isHost ? View.VISIBLE : View.GONE);

        // Haritayi ciz
        empireMapView.setMapData(s, myPlayerId, selectedRegionId, pendingOrderMode, draftOrders);

        boolean isPlanning = "PLANNING".equals(s.phase);
        SubmittedTurn mySub = latestSnapshot.submissions.get(myPlayerId);
        boolean lockedAlready = (lastSubmittedStep == s.step) || (mySub != null && mySub.step == s.step);

        // Secili bolge istihbarati
        updateRegionIntelCard(s, isPlanning && !lockedAlready);

        // Adim adim yonlendirme mesaji
        updateCoachTip(s, isPlanning, lockedAlready);

        // Emir butonlari sadece PLANNING + kilitlenmemis + kendi bolgen seciliyken gorunur
        RegionState selR = (selectedRegionId >= 0) ? s.getRegion(selectedRegionId) : null;
        boolean canOrderSelected = isPlanning && !lockedAlready && selR != null && myPlayerId.equals(selR.ownerId);
        panelOrderControls.setVisibility(canOrderSelected ? View.VISIBLE : View.GONE);

        // Sag besleme: PLANNING -> VP & Kilit durumu | RESOLVE -> Savas Raporu + VP
        renderRightFeed(s, latestSnapshot.submissions);

        // Alt ana butonlar
        btnLockOrders.setVisibility(View.GONE);
        btnNextRound.setVisibility(View.GONE);
        tvWaitStatus.setVisibility(View.GONE);

        if (isPlanning) {
            if (!lockedAlready) {
                int myOwned = countMyRegions(s);
                int orderedCnt = draftOrders.size();
                btnLockOrders.setVisibility(View.VISIBLE);
                btnLockOrders.setText("EMİRLERİ KİLİTLE (" + orderedCnt + "/" + myOwned + " Bölge)");
            } else {
                int ready = countSubmittedPlayers(s, latestSnapshot.submissions);
                tvWaitStatus.setVisibility(View.VISIBLE);
                tvWaitStatus.setText("Emirlerin kilitli! Hazır hanedanlar: " + ready + "/" + s.players.size());
            }
        } else if ("RESOLVE".equals(s.phase)) {
            if (isHost) {
                btnNextRound.setVisibility(View.VISIBLE);
                btnNextRound.setText(s.round >= s.maxRounds
                        ? "\uD83C\uDFC6 BÜYÜK PODYUMU GÖSTER"
                        : "SONRAKİ TURA GEÇ (" + (s.round + 1) + "/" + s.maxRounds + ")");
            } else {
                tvWaitStatus.setVisibility(View.VISIBLE);
                tvWaitStatus.setText("Konsey lideri sonraki turu başlatıyor...");
            }
        }
    }

    private void updateRegionIntelCard(RoomState s, boolean showDraft) {
        if (selectedRegionId < 0) {
            tvRegionIntel.setText("Bölge İstihbaratı: Haritada herhangi bir bölgeye dokunarak güç, sahip ve komşularını gör.");
            return;
        }
        RegionState r = s.getRegion(selectedRegionId);
        if (r == null) return;

        Player owner = (!r.ownerId.isEmpty()) ? s.players.get(r.ownerId) : null;
        String ownerTxt = (owner != null) ? (owner.getEmblem() + " " + owner.name) : "Tarafsız Garnizon";
        if (owner != null && owner.capitalRegionId == r.id) ownerTxt += " (Dokunulmaz Başkent)";

        StringBuilder nb = new StringBuilder();
        int[] adjs = EmpireModels.ADJACENCY[r.id];
        for (int i = 0; i < adjs.length; i++) {
            if (i > 0) nb.append(", ");
            nb.append(EmpireModels.REGION_NAMES[adjs[i]].replace(" Başkenti", ""));
        }

        StringBuilder info = new StringBuilder();
        info.append(EmpireModels.REGION_NAMES[r.id]).append("  •  ").append(EmpireModels.regionTypeLabel(r.id)).append("\n");
        info.append("Sahip: ").append(ownerTxt).append("   |   Ordu: ").append(r.army).append("\n");
        info.append("Komşular: ").append(nb.toString());

        if (showDraft && myPlayerId.equals(r.ownerId)) {
            Order ord = draftOrders.get(r.id);
            info.append("\nEmrin: ").append(formatOrderSummary(ord));
        }
        tvRegionIntel.setText(info.toString());
    }

    private String formatOrderSummary(Order o) {
        if (o == null) return "Henüz emir verilmedi (boş kalırsa Savunma +1)";
        if ("ATTACK".equals(o.type)) return "SALDIRI → " + EmpireModels.REGION_NAMES[o.targetRegion];
        if ("SUPPORT".equals(o.type)) return "DESTEK (+2) → " + EmpireModels.REGION_NAMES[o.targetRegion];
        if ("PRODUCE".equals(o.type)) return "ÜRETİM (+1 Yeni Ordu)";
        return "SAVUNMA (+1 Savunma Gücü)";
    }

    private void updateCoachTip(RoomState s, boolean isPlanning, boolean locked) {
        if (!isPlanning) {
            tvCoachTip.setText("Haritadaki okları ve aşağıdaki Savaş Raporunu inceleyin. Müttefikleriniz sözünde durdu mu?");
            return;
        }
        if (locked) {
            tvCoachTip.setText("Emirlerin gizlice kilitlendi! Tüm hanedanlar kilitleyince savaş okları aynı anda açılacak.");
            return;
        }
        if ("ATTACK".equals(pendingOrderMode)) {
            tvCoachTip.setText("HEDEF SEÇ: Haritada KIRMIZI parlayan komşu bölgeye dokun! (Kendi komşuna dokunursan ordu sevk edersin.)");
            return;
        }
        if ("SUPPORT".equals(pendingOrderMode)) {
            tvCoachTip.setText("DESTEK SEÇ: Haritada ALTIN parlayan komşu bölgeye dokun! İster kendi ister dostunun ordusuna +2 Güç ver!");
            return;
        }
        int owned = countMyRegions(s);
        int done = draftOrders.size();
        if (done < owned) {
            tvCoachTip.setText("Sarı halkalı kendi bölgene dokun ve aşağıdan emir ver! (" + done + "/" + owned + " bölge hazır)");
        } else {
            tvCoachTip.setText("Tüm bölgelerinin emri hazır! Değiştirmek istersen dokunabilir veya 'EMİRLERİ KİLİTLE'ye basabilirsin.");
        }
    }

    private void renderRightFeed(RoomState s, Map<String, SubmittedTurn> subs) {
        layoutRightFeed.removeAllViews();

        if ("RESOLVE".equals(s.phase)) {
            addFeedHeader("SAVAŞ & DİPLOMASİ RAPORU (Tur " + s.round + ")");
            for (String line : s.battleLog) {
                TextView tv = new TextView(this);
                tv.setText("• " + line);
                tv.setTextSize(13f);
                tv.setTextColor(ContextCompat.getColor(this,
                        line.contains("FETİH") || line.contains("YAĞMA") ? R.color.accent_brass
                                : (line.contains("KESİLDİ") || line.contains("ÇARPIŞMA") ? R.color.accent_crimson
                                : R.color.text_primary)));
                tv.setPadding(dp(4), dp(3), dp(4), dp(4));
                layoutRightFeed.addView(tv);
            }
            addFeedHeader("GÜNCEL ZAFER PUANI (VP)");
        } else {
            addFeedHeader("HANEDANLAR & ZAFER PUANI (VP)");
        }

        List<Player> ranked = EmpireEngine.getLeaderboard(s);
        for (Player p : ranked) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(p.id.equals(myPlayerId) ? R.drawable.bg_panel_brass : R.drawable.bg_pill);
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, 0, 0, dp(4));
            row.setLayoutParams(rlp);

            String lockTag = "";
            if ("PLANNING".equals(s.phase)) {
                SubmittedTurn st = subs.get(p.id);
                if (st != null && st.step == s.step) lockTag = " [Kilitli]";
            }

            int regCount = 0;
            for (RegionState r : s.regions) if (p.id.equals(r.ownerId)) regCount++;

            TextView tvL = new TextView(this);
            tvL.setText(p.getEmblem() + " " + p.name + lockTag);
            tvL.setTextSize(13.5f);
            tvL.setTextColor(p.getColor());
            tvL.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvR = new TextView(this);
            tvR.setText(regCount + " Bölge • " + p.vp + " VP");
            tvR.setTextSize(13f);
            tvR.setTextColor(ContextCompat.getColor(this, R.color.accent_brass));

            row.addView(tvL);
            row.addView(tvR);
            layoutRightFeed.addView(row);
        }
    }

    private void addFeedHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(12.5f);
        tv.setTextColor(ContextCompat.getColor(this, R.color.accent_sky));
        tv.setPadding(dp(2), dp(6), dp(2), dp(4));
        layoutRightFeed.addView(tv);
    }

    private void renderGameOver(RoomState s) {
        List<Player> ranked = EmpireEngine.getLeaderboard(s);
        layoutPodiumList.removeAllViews();

        for (int i = 0; i < ranked.size(); i++) {
            Player p = ranked.get(i);
            String rank = (i == 0) ? "\uD83C\uDFC6 1." : (i == 1 ? "\u2B50 2." : (i == 2 ? "\uD83C\uDF1F 3." : (i + 1) + "."));
            String badge = EmpireEngine.getTitleBadge(p, ranked);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(i == 0 ? R.drawable.bg_panel_brass : R.drawable.bg_pill);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(8));
            row.setLayoutParams(lp);

            TextView tvName = new TextView(this);
            tvName.setText(rank + "  " + p.getEmblem() + " " + p.name + "   (" + badge + ")\n"
                    + "Fetih: " + p.conquests + "  •  Savunma: " + p.defensesWon + "  •  Destek: " + p.supportsGiven);
            tvName.setTextSize(16f);
            tvName.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            tvName.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvScore = new TextView(this);
            tvScore.setText(p.vp + " VP");
            tvScore.setTextSize(23f);
            tvScore.setTextColor(ContextCompat.getColor(this, R.color.accent_brass));

            row.addView(tvName);
            row.addView(tvScore);
            layoutPodiumList.addView(row);
        }

        btnPlayAgain.setVisibility(isHost ? View.VISIBLE : View.GONE);
    }

    private int countMyRegions(RoomState s) {
        int c = 0;
        for (RegionState r : s.regions) if (myPlayerId.equals(r.ownerId)) c++;
        return c;
    }

    private int countSubmittedPlayers(RoomState s, Map<String, SubmittedTurn> subs) {
        int c = 0;
        for (Player p : s.players.values()) {
            SubmittedTurn st = subs.get(p.id);
            if (st != null && st.step == s.step) c++;
        }
        return c;
    }

    private void confirmLeaveGame() {
        new AlertDialog.Builder(this)
                .setTitle("Konseyden Ayrıl")
                .setMessage("Ana menüye dönmek istiyor musun?")
                .setPositiveButton("Evet, Çık", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { leaveRoomToHome(); }
                })
                .setNegativeButton("İptal", null)
                .show();
    }

    private void leaveRoomToHome() {
        stopPolling();
        currentRoomCode = null;
        isHost = false;
        latestSnapshot = null;
        showingGuide = false;
        draftOrders.clear();
        selectedRegionId = -1;
        pendingOrderMode = "";
        showBasePanel("HOME");
    }

    private void showBasePanel(String name) {
        activeBasePanel = name;
        updateVisiblePanels();
    }

    private void updateVisiblePanels() {
        panelGuide.setVisibility(showingGuide ? View.VISIBLE : View.GONE);
        panelHome.setVisibility(!showingGuide && "HOME".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
        panelLobby.setVisibility(!showingGuide && "LOBBY".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
        panelGame.setVisibility(!showingGuide && "GAME".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
        panelGameOver.setVisibility(!showingGuide && "GAME_OVER".equals(activeBasePanel) ? View.VISIBLE : View.GONE);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        if (showingGuide) {
            showingGuide = false;
            updateVisiblePanels();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopPolling();
        if (firebase != null) firebase.shutdown();
        if (audio != null) audio.shutdown();
    }
}
