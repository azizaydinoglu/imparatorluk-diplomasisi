package com.imparatorluk.oyun;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Imparatorluk Diplomasisi veri modelleri ve 15 bolgelik simetrik kita grafi.
 * Tum emojiler Android 5.1 Lollipop (Unicode 6.0) ile %100 uyumludur.
 */
public class EmpireModels {

    public static final int REGION_COUNT = 15; // 0: Taht, 1..7: Ic Kaleler, 8..14: Baskentler

    // Yetiskinlere ozel 8 Soylu Hanedan (Unicode 6.0 garantili amblemler + asalet renkleri)
    public static final String[] HOUSE_EMBLEMS = new String[]{
            "\uD83D\uDC51", // Altin Hanedan
            "\uD83D\uDC09", // Ejderha Birligi
            "\uD83D\uDC3A", // Kuzey Kurtlari
            "\u26A1",       // Simsek Cumhuriyeti
            "\uD83D\uDD25", // Alev Konseyi
            "\u26F5",       // Deniz Imparatorlugu
            "\uD83D\uDC2F", // Kaplan Lejyonu
            "\uD83C\uDF1F"  // Yildiz Senatosu
    };

    public static final String[] HOUSE_NAMES = new String[]{
            "Altın Hanedan",
            "Ejderha Birliği",
            "Kuzey Kurtları",
            "Şimşek Konseyi",
            "Alev İmparatorluğu",
            "Deniz Birliği",
            "Kaplan Lejyonu",
            "Yıldız Senatosu"
    };

    public static final int[] HOUSE_COLORS = new int[]{
            0xFFE2BE6B, // Pirinc Altin
            0xFFEF4444, // Kizil
            0xFF38BDF8, // Kraliyet Mavi
            0xFF34D399, // Zumrut Yesil
            0xFFC084FC, // Mor Ametist
            0xFFFB923C, // Kehribar Turuncu
            0xFFF472B6, // Yakut Pembe
            0xFF2DD4BF  // Turkuaz
    };

    public static final String[] REGION_NAMES = new String[]{
            "İmparatorluk Tahtı", // 0 (Merkez, +3 VP)
            "Demir Kale",         // 1 (Ic halka, +2 VP)
            "Altın Liman",        // 2
            "Zümrüt Hisar",       // 3
            "Gümüş Geçit",        // 4
            "Kızıl Burç",         // 5
            "Kuzey Kulesi",       // 6
            "Doğu Kalesi",        // 7
            "Kuzey Başkenti",     // 8 (Dis halka, +1 VP, Dokunulmaz)
            "Doğu Başkenti",      // 9
            "Güneydoğu Başkenti", // 10
            "Güney Başkenti",     // 11
            "Güneybatı Başkenti", // 12
            "Batı Başkenti",      // 13
            "Kuzeybatı Başkenti"  // 14
    };

    public static final int[] REGION_VP = new int[]{
            3,                   // 0: Taht
            2, 2, 2, 2, 2, 2, 2, // 1..7: Ic kaleler
            1, 1, 1, 1, 1, 1, 1  // 8..14: Baskentler
    };

    // 100% simetrik komsuluk grafi (her baskentin 4 komsusu var ve Taht'a tam 2 adim!)
    public static final int[][] ADJACENCY = new int[][]{
            {1, 2, 3, 4, 5, 6, 7}, // 0: Merkez Taht
            {0, 2, 7, 8, 9},       // 1: Demir Kale
            {0, 1, 3, 9, 10},      // 2: Altin Liman
            {0, 2, 4, 10, 11},     // 3: Zumrut Hisar
            {0, 3, 5, 11, 12},     // 4: Gumus Gecit
            {0, 4, 6, 12, 13},     // 5: Kizil Burc
            {0, 5, 7, 13, 14},     // 6: Kuzey Kulesi
            {0, 6, 1, 14, 8},      // 7: Dogu Kalesi
            {7, 1, 14, 9},         // 8: Baskent 1
            {1, 2, 8, 10},         // 9: Baskent 2
            {2, 3, 9, 11},         // 10: Baskent 3
            {3, 4, 10, 12},        // 11: Baskent 4
            {4, 5, 11, 13},        // 12: Baskent 5
            {5, 6, 12, 14},        // 13: Baskent 6
            {6, 7, 13, 8}          // 14: Baskent 7
    };

    public static boolean areNeighbors(int a, int b) {
        if (a < 0 || a >= ADJACENCY.length) return false;
        for (int n : ADJACENCY[a]) {
            if (n == b) return true;
        }
        return false;
    }

    public static String regionTypeLabel(int id) {
        if (id == 0) return "Merkez Taht (+3 VP/tur)";
        if (id <= 7) return "İç Kale (+2 VP/tur)";
        return "Başkent (+1 VP/tur • Dokunulmaz)";
    }

    public static class Player {
        public String id;
        public String name;
        public int houseIndex;
        public long joinedAt;
        public int capitalRegionId;
        public int vp;
        public int conquests;
        public int defensesWon;
        public int supportsGiven;

        public String getEmblem() {
            return HOUSE_EMBLEMS[Math.abs(houseIndex) % HOUSE_EMBLEMS.length];
        }

        public int getColor() {
            return HOUSE_COLORS[Math.abs(houseIndex) % HOUSE_COLORS.length];
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("name", name);
            o.put("houseIndex", houseIndex);
            o.put("joinedAt", joinedAt);
            o.put("capitalRegionId", capitalRegionId);
            o.put("vp", vp);
            o.put("conquests", conquests);
            o.put("defensesWon", defensesWon);
            o.put("supportsGiven", supportsGiven);
            return o;
        }

        public static Player fromJson(String keyId, JSONObject o) {
            Player p = new Player();
            p.id = o.optString("id", keyId);
            p.name = o.optString("name", "İmparator");
            p.houseIndex = o.optInt("houseIndex", 0);
            p.joinedAt = o.optLong("joinedAt", 0);
            p.capitalRegionId = o.optInt("capitalRegionId", -1);
            p.vp = o.optInt("vp", 0);
            p.conquests = o.optInt("conquests", 0);
            p.defensesWon = o.optInt("defensesWon", 0);
            p.supportsGiven = o.optInt("supportsGiven", 0);
            return p;
        }
    }

    public static class RegionState {
        public int id;
        public String ownerId; // "" ise Tarafsiz
        public int army;

        public RegionState() {}

        public RegionState(int id, String ownerId, int army) {
            this.id = id;
            this.ownerId = ownerId != null ? ownerId : "";
            this.army = army;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("ownerId", ownerId != null ? ownerId : "");
            o.put("army", army);
            return o;
        }

        public static RegionState fromJson(JSONObject o) {
            RegionState r = new RegionState();
            r.id = o.optInt("id", 0);
            r.ownerId = o.optString("ownerId", "");
            r.army = o.optInt("army", 1);
            return r;
        }
    }

    public static class Order {
        public int fromRegion;
        public String ownerId;
        public String type; // ATTACK, DEFEND, SUPPORT, PRODUCE
        public int targetRegion; // ATTACK ve SUPPORT icin hedef
        public boolean cutOrFailed; // Cozumde destek kesildi / uretim bozuldu / saldiri puskurtuldu

        public Order() {}

        public Order(int fromRegion, String ownerId, String type, int targetRegion) {
            this.fromRegion = fromRegion;
            this.ownerId = ownerId;
            this.type = type;
            this.targetRegion = targetRegion;
            this.cutOrFailed = false;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("fromRegion", fromRegion);
            o.put("ownerId", ownerId != null ? ownerId : "");
            o.put("type", type != null ? type : "DEFEND");
            o.put("targetRegion", targetRegion);
            o.put("cutOrFailed", cutOrFailed);
            return o;
        }

        public static Order fromJson(JSONObject o) {
            Order ord = new Order();
            ord.fromRegion = o.optInt("fromRegion", 0);
            ord.ownerId = o.optString("ownerId", "");
            ord.type = o.optString("type", "DEFEND");
            ord.targetRegion = o.optInt("targetRegion", -1);
            ord.cutOrFailed = o.optBoolean("cutOrFailed", false);
            return ord;
        }
    }

    public static class SubmittedTurn {
        public int step;
        public List<Order> orders = new ArrayList<>();

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("step", step);
            JSONArray arr = new JSONArray();
            for (Order ord : orders) arr.put(ord.toJson());
            o.put("orders", arr);
            return o;
        }

        public static SubmittedTurn fromJson(JSONObject o) {
            if (o == null) return null;
            SubmittedTurn st = new SubmittedTurn();
            st.step = o.optInt("step", 0);
            JSONArray arr = o.optJSONArray("orders");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject item = arr.optJSONObject(i);
                    if (item != null) st.orders.add(Order.fromJson(item));
                }
            }
            return st;
        }
    }

    public static class RoomState {
        public String hostId = "";
        public String phase = "LOBBY"; // LOBBY, PLANNING, RESOLVE, GAME_OVER
        public int round = 0;
        public int maxRounds = 12; // Host lobide 8, 12, 16 veya 20 secebilir!
        public int step = 1;
        public String headline = "";
        public String subline = "";
        public List<RegionState> regions = new ArrayList<>();
        public List<Order> resolvedOrders = new ArrayList<>();
        public List<String> battleLog = new ArrayList<>();
        public Map<String, Player> players = new LinkedHashMap<>();

        public List<Player> getOrderedPlayers() {
            List<Player> list = new ArrayList<>(players.values());
            Collections.sort(list, new Comparator<Player>() {
                @Override
                public int compare(Player a, Player b) {
                    int c = Long.compare(a.joinedAt, b.joinedAt);
                    return c != 0 ? c : a.id.compareTo(b.id);
                }
            });
            return list;
        }

        public RegionState getRegion(int id) {
            for (RegionState r : regions) {
                if (r.id == id) return r;
            }
            return null;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("hostId", hostId);
            o.put("phase", phase);
            o.put("round", round);
            o.put("maxRounds", maxRounds);
            o.put("step", step);
            o.put("headline", headline);
            o.put("subline", subline);

            JSONArray regArr = new JSONArray();
            for (RegionState r : regions) regArr.put(r.toJson());
            o.put("regions", regArr);

            JSONArray ordArr = new JSONArray();
            for (Order ord : resolvedOrders) ordArr.put(ord.toJson());
            o.put("resolvedOrders", ordArr);

            JSONArray logArr = new JSONArray();
            for (String line : battleLog) logArr.put(line);
            o.put("battleLog", logArr);

            JSONObject pObj = new JSONObject();
            for (Map.Entry<String, Player> e : players.entrySet()) {
                pObj.put(e.getKey(), e.getValue().toJson());
            }
            o.put("players", pObj);
            return o;
        }

        public static RoomState fromJson(JSONObject o) {
            RoomState s = new RoomState();
            if (o == null) return s;
            s.hostId = o.optString("hostId", "");
            s.phase = o.optString("phase", "LOBBY");
            s.round = o.optInt("round", 0);
            s.maxRounds = o.optInt("maxRounds", 12);
            s.step = o.optInt("step", 1);
            s.headline = o.optString("headline", "");
            s.subline = o.optString("subline", "");

            JSONArray regArr = o.optJSONArray("regions");
            if (regArr != null) {
                for (int i = 0; i < regArr.length(); i++) {
                    JSONObject item = regArr.optJSONObject(i);
                    if (item != null) s.regions.add(RegionState.fromJson(item));
                }
            }
            JSONArray ordArr = o.optJSONArray("resolvedOrders");
            if (ordArr != null) {
                for (int i = 0; i < ordArr.length(); i++) {
                    JSONObject item = ordArr.optJSONObject(i);
                    if (item != null) s.resolvedOrders.add(Order.fromJson(item));
                }
            }
            JSONArray logArr = o.optJSONArray("battleLog");
            if (logArr != null) {
                for (int i = 0; i < logArr.length(); i++) {
                    s.battleLog.add(logArr.optString(i, ""));
                }
            }
            JSONObject pObj = o.optJSONObject("players");
            if (pObj != null) {
                Iterator<String> keys = pObj.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject item = pObj.optJSONObject(k);
                    if (item != null) s.players.put(k, Player.fromJson(k, item));
                }
            }
            return s;
        }
    }

    public static class RoomSnapshot {
        public RoomState state;
        public Map<String, Player> lobbyPlayers = new LinkedHashMap<>();
        public Map<String, SubmittedTurn> submissions = new LinkedHashMap<>();

        public static RoomSnapshot fromJson(JSONObject root) {
            RoomSnapshot snap = new RoomSnapshot();
            if (root == null) return snap;

            JSONObject st = root.optJSONObject("state");
            if (st != null) snap.state = RoomState.fromJson(st);

            JSONObject lp = root.optJSONObject("lobbyPlayers");
            if (lp != null) {
                Iterator<String> keys = lp.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject item = lp.optJSONObject(k);
                    if (item != null) snap.lobbyPlayers.put(k, Player.fromJson(k, item));
                }
            }

            JSONObject sub = root.optJSONObject("submissions");
            if (sub != null) {
                Iterator<String> keys = sub.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    JSONObject item = sub.optJSONObject(k);
                    if (item != null) snap.submissions.put(k, SubmittedTurn.fromJson(item));
                }
            }
            return snap;
        }
    }
}
