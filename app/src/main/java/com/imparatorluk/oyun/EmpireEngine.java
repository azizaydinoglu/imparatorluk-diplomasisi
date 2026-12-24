package com.imparatorluk.oyun;

import com.imparatorluk.oyun.EmpireModels.Order;
import com.imparatorluk.oyun.EmpireModels.Player;
import com.imparatorluk.oyun.EmpireModels.RegionState;
import com.imparatorluk.oyun.EmpireModels.RoomState;
import com.imparatorluk.oyun.EmpireModels.SubmittedTurn;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Imparatorluk Diplomasisi — %0 sans, %100 es zamanli diplomasi & savas cozum motoru.
 * Destegi kesme, uretim bozma, standoff (carpismali geri sekme), dokunulmaz baskent ve VP hesaplama.
 */
public class EmpireEngine {

    public static RoomState createLobby(String hostId, int maxRounds) {
        RoomState s = new RoomState();
        s.hostId = hostId;
        s.phase = "LOBBY";
        s.maxRounds = maxRounds;
        s.step = 1;
        s.headline = "Hanedanlar Konseye Katılıyor...";
        s.subline = "Oda kurucu tur sayısını (8 / 12 / 16 / 20) seçip savaşı başlatabilir.";
        return s;
    }

    public static void startNewGame(RoomState state, Map<String, Player> lobbyPlayers, int chosenRounds) {
        state.maxRounds = Math.max(8, chosenRounds);
        state.players.clear();
        List<Player> ordered = new ArrayList<>(lobbyPlayers.values());
        Collections.sort(ordered, new Comparator<Player>() {
            @Override
            public int compare(Player a, Player b) {
                int c = Long.compare(a.joinedAt, b.joinedAt);
                return c != 0 ? c : a.id.compareTo(b.id);
            }
        });

        // 15 bolgeyi tarafsiz olarak kur
        state.regions.clear();
        state.regions.add(new RegionState(0, "", 2)); // Merkez Taht: Tarafsiz 2 Ordu
        for (int i = 1; i < EmpireModels.REGION_COUNT; i++) {
            state.regions.add(new RegionState(i, "", 1)); // Kaleler & bos baskentler: 1 Ordu
        }

        // Katilan 2..7 oyuncuyu 7 dis baskente esit ve simetrik dagit!
        int n = Math.min(7, ordered.size());
        for (int i = 0; i < n; i++) {
            Player src = ordered.get(i);
            Player p = new Player();
            p.id = src.id;
            p.name = src.name;
            p.houseIndex = src.houseIndex;
            p.joinedAt = src.joinedAt;
            int capId = 8 + ((i * 7) / n);
            p.capitalRegionId = capId;
            p.vp = 0;
            p.conquests = 0;
            p.defensesWon = 0;
            p.supportsGiven = 0;
            state.players.put(p.id, p);

            RegionState cap = state.getRegion(capId);
            if (cap != null) {
                cap.ownerId = p.id;
                cap.army = 4; // Herkes esit 4 orduyla baslar (%0 sans!)
            }
        }

        state.round = 1;
        state.resolvedOrders.clear();
        state.battleLog.clear();
        state.battleLog.add("1. Tur başladı! Her hanedan kendi Dokunulmaz Başkentinde 4 Orduyla hazır.");
        state.battleLog.add("İpucu: İç Kaleler +2 VP, Merkez İmparatorluk Tahtı +3 VP kazandırır.");
        state.phase = "PLANNING";
        state.step += 1;
        state.headline = "Tur 1/" + state.maxRounds + " — Diplomasi & Gizli Emirler";
        state.subline = "Masada ittifak kurun, haritadan bölgelerinize gizli emir verip kilitleyin!";
    }

    public static boolean allSubmitted(RoomState state, Map<String, SubmittedTurn> subs) {
        if (state.players.isEmpty()) return false;
        for (Player p : state.players.values()) {
            SubmittedTurn st = subs.get(p.id);
            if (st == null || st.step != state.step) return false;
        }
        return true;
    }

    public static void resolveTurn(RoomState state, Map<String, SubmittedTurn> subs) {
        Map<Integer, Order> orderByRegion = new HashMap<>();

        // 1. Tum emirleri topla (emir verilmeyen sahip olunan bolge otomatik DEFEND olur)
        for (Player p : state.players.values()) {
            SubmittedTurn st = subs.get(p.id);
            if (st != null && st.step == state.step) {
                for (Order o : st.orders) {
                    RegionState rs = state.getRegion(o.fromRegion);
                    if (rs != null && p.id.equals(rs.ownerId)) {
                        Order clean = new Order(o.fromRegion, p.id, o.type, o.targetRegion);
                        if (("ATTACK".equals(clean.type) || "SUPPORT".equals(clean.type))
                                && !EmpireModels.areNeighbors(clean.fromRegion, clean.targetRegion)) {
                            clean.type = "DEFEND";
                            clean.targetRegion = -1;
                        }
                        orderByRegion.put(clean.fromRegion, clean);
                    }
                }
            }
        }
        for (RegionState r : state.regions) {
            if (r.ownerId != null && !r.ownerId.isEmpty() && !orderByRegion.containsKey(r.id)) {
                orderByRegion.put(r.id, new Order(r.id, r.ownerId, "DEFEND", -1));
            }
        }

        // Savas oncesi ordu snapshot'i (tam es zamanli cozum icin!)
        int[] preArmy = new int[EmpireModels.REGION_COUNT];
        for (RegionState r : state.regions) preArmy[r.id] = r.army;

        // Gelen dusman saldirilarini haritala
        Map<Integer, List<Order>> attacksByTarget = new HashMap<>();
        for (Order o : orderByRegion.values()) {
            if ("ATTACK".equals(o.type) && o.targetRegion >= 0) {
                List<Order> list = attacksByTarget.get(o.targetRegion);
                if (list == null) {
                    list = new ArrayList<>();
                    attacksByTarget.put(o.targetRegion, list);
                }
                list.add(o);
            }
        }

        List<String> log = new ArrayList<>();

        // 2. DESTEGI KESME & URETIMI BOZMA
        int[] supportBonus = new int[EmpireModels.REGION_COUNT];
        for (Order o : orderByRegion.values()) {
            List<Order> incoming = attacksByTarget.get(o.fromRegion);
            boolean attackedByEnemy = false;
            String attackerName = "";
            if (incoming != null) {
                for (Order atk : incoming) {
                    if (!atk.ownerId.equals(o.ownerId)) {
                        attackedByEnemy = true;
                        attackerName = playerName(state, atk.ownerId);
                        break;
                    }
                }
            }

            if ("SUPPORT".equals(o.type)) {
                if (attackedByEnemy) {
                    o.cutOrFailed = true;
                    log.add("\u26A1 DESTEK KESİLDİ: " + playerName(state, o.ownerId) + " ("
                            + EmpireModels.REGION_NAMES[o.fromRegion] + ") desteği " + attackerName
                            + " saldırısıyla iptal oldu!");
                } else if (o.targetRegion >= 0 && o.targetRegion < EmpireModels.REGION_COUNT) {
                    supportBonus[o.targetRegion] += 2;
                    Player sup = state.players.get(o.ownerId);
                    if (sup != null) sup.supportsGiven++;
                    log.add("\u2B50 DESTEK (+2): " + playerName(state, o.ownerId) + " → "
                            + EmpireModels.REGION_NAMES[o.targetRegion] + " ordusunu güçlendirdi.");
                }
            } else if ("PRODUCE".equals(o.type)) {
                if (attackedByEnemy) {
                    o.cutOrFailed = true;
                    log.add("ÜRETİM BOZULDU: " + playerName(state, o.ownerId) + " ("
                            + EmpireModels.REGION_NAMES[o.fromRegion] + ") saldırı altında kaldığı için ordu basamadı!");
                } else {
                    RegionState rs = state.getRegion(o.fromRegion);
                    if (rs != null && rs.army < 9) {
                        rs.army++;
                        preArmy[rs.id] = rs.army;
                        log.add("\uD83D\uDCB0 TAKVİYE: " + playerName(state, o.ownerId) + ", "
                                + EmpireModels.REGION_NAMES[rs.id] + " bölgesinde +1 Ordu üretti (Ordu: " + rs.army + ").");
                    }
                }
            }
        }

        // 3. TUM SAVASLARI HEDEF BOLGEYE GORE COZ
        for (Map.Entry<Integer, List<Order>> entry : attacksByTarget.entrySet()) {
            int targetId = entry.getKey();
            List<Order> attackers = entry.getValue();
            RegionState targetR = state.getRegion(targetId);
            if (targetR == null || attackers.isEmpty()) continue;

            // Ayni oyuncunun birden fazla bolgeden saldirisini veya farkli oyunculari karsilastir
            Order bestOrder = null;
            int bestPower = -1;
            boolean tieAtTop = false;

            for (Order atk : attackers) {
                if (atk.ownerId.equals(targetR.ownerId)) {
                    // Kendi bolgesine takviye tasimasi
                    RegionState fromR = state.getRegion(atk.fromRegion);
                    if (fromR != null && fromR.army > 1) {
                        int move = fromR.army - 1;
                        fromR.army = 1;
                        targetR.army = Math.min(9, targetR.army + move);
                        log.add("SEVKİYAT: " + playerName(state, atk.ownerId) + ", "
                                + EmpireModels.REGION_NAMES[targetId] + " bölgesine +" + move + " ordu kaydırdı.");
                    }
                    continue;
                }

                int power = preArmy[atk.fromRegion] + supportBonus[atk.fromRegion];
                if (power > bestPower) {
                    bestPower = power;
                    bestOrder = atk;
                    tieAtTop = false;
                } else if (power == bestPower && bestOrder != null && !atk.ownerId.equals(bestOrder.ownerId)) {
                    tieAtTop = true;
                }
            }

            if (bestOrder == null) continue;

            if (tieAtTop) {
                for (Order atk : attackers) atk.cutOrFailed = true;
                log.add("\uD83D\uDCA5 ÇARPIŞMA (Standoff): " + EmpireModels.REGION_NAMES[targetId]
                        + " üzerinde eşit güçte (" + bestPower + ") saldırılar çarpışıp geri sekti!");
                continue;
            }

            // En guclu tek saldiran vs Savunma!
            Order defOrd = orderByRegion.get(targetId);
            int defBonus = (defOrd != null && "DEFEND".equals(defOrd.type)) ? 1 : 0;
            int defSup = (defOrd == null || !"ATTACK".equals(defOrd.type)) ? supportBonus[targetId] : 0;
            int defPower = preArmy[targetId] + defBonus + defSup;

            Player attackerP = state.players.get(bestOrder.ownerId);
            Player defenderP = (targetR.ownerId != null && !targetR.ownerId.isEmpty())
                    ? state.players.get(targetR.ownerId) : null;

            if (bestPower > defPower) {
                // Diger tum kaybeden saldiranlari isaretle
                for (Order atk : attackers) {
                    if (atk != bestOrder) atk.cutOrFailed = true;
                }

                // Dokunulmaz Baskent kontrolu (ELENME YOK!)
                if (defenderP != null && defenderP.capitalRegionId == targetId) {
                    targetR.army = Math.max(1, targetR.army - 1);
                    if (attackerP != null) attackerP.vp += 2;
                    log.add("\uD83D\uDD25 BAŞKENT YAĞMASI: " + playerName(state, bestOrder.ownerId)
                            + " (" + bestPower + ") → " + EmpireModels.REGION_NAMES[targetId]
                            + " (" + defPower + ") yağmalandı (+2 VP Ganimet, Başkent düşmedi!).");
                } else {
                    // FETIH!
                    RegionState fromR = state.getRegion(bestOrder.fromRegion);
                    int moved = 1;
                    if (fromR != null) {
                        moved = Math.max(1, fromR.army - 1);
                        fromR.army = Math.max(1, fromR.army - moved);
                    }
                    targetR.ownerId = bestOrder.ownerId;
                    targetR.army = Math.min(9, moved);
                    if (attackerP != null) attackerP.conquests++;
                    log.add("\uD83D\uDC51 FETİH: " + playerName(state, bestOrder.ownerId)
                            + " (Güç " + bestPower + ") → " + EmpireModels.REGION_NAMES[targetId]
                            + " (Savunma " + defPower + ") bölgesini ele geçirdi!");
                }
            } else {
                for (Order atk : attackers) atk.cutOrFailed = true;
                if (defenderP != null) defenderP.defensesWon++;
                log.add("SAVUNMA BAŞARILI: " + EmpireModels.REGION_NAMES[targetId]
                        + " (Savunma " + defPower + "), " + playerName(state, bestOrder.ownerId)
                        + " saldırısını (Güç " + bestPower + ") püskürttü!");
            }
        }

        // 4. TUR SONU ZAFER PUANI (VP) DAGITIMI + BASKENT CAN SIMIDI
        StringBuilder vpLine = new StringBuilder("\uD83C\uDFC6 Tur " + state.round + " VP Kazancı: ");
        List<Player> ordered = state.getOrderedPlayers();
        for (int i = 0; i < ordered.size(); i++) {
            Player p = ordered.get(i);
            int gainedVp = 0;
            int ownedCount = 0;
            for (RegionState r : state.regions) {
                if (p.id.equals(r.ownerId)) {
                    gainedVp += EmpireModels.REGION_VP[r.id];
                    ownedCount++;
                }
            }
            p.vp += gainedVp;

            // Eger oyuncu tek basina baskentinde 1 orduya dustuyse bedava +1 takviye
            RegionState myCap = state.getRegion(p.capitalRegionId);
            if (myCap != null && ownedCount == 1 && myCap.army < 2) {
                myCap.army = 2;
            }

            if (i > 0) vpLine.append(" | ");
            vpLine.append(p.getEmblem()).append(" ").append(p.name).append(" +").append(gainedVp);
        }
        log.add(vpLine.toString());

        if (log.size() == 1) {
            log.add(0, "Bu turda savaş çıkmadı — hanedanlar sessizce güç topladı.");
        }

        state.resolvedOrders = new ArrayList<>(orderByRegion.values());
        state.battleLog = log;
        state.phase = "RESOLVE";
        state.step += 1;
        state.headline = "Tur " + state.round + "/" + state.maxRounds + " — Savaş & Diplomasi Sonuçları";
        state.subline = "Haritada tüm emir oklarını ve sağdaki raporu inceleyin!";
    }

    public static void advanceNextRound(RoomState state) {
        if (state.round >= state.maxRounds) {
            state.phase = "GAME_OVER";
            state.step += 1;
            state.headline = "\uD83C\uDFC6 BÜYÜK İMPARATORLUK SONUÇLARI!";
            state.subline = state.maxRounds + " turun tamamı sona erdi!";
            return;
        }
        state.round += 1;
        state.resolvedOrders.clear();
        state.phase = "PLANNING";
        state.step += 1;
        state.headline = "Tur " + state.round + "/" + state.maxRounds + " — Diplomasi & Gizli Emirler";
        state.subline = "Bölgelerinize gizli emirlerinizi verin ve 'EMİRLERİ KİLİTLE'ye basın!";
    }

    public static List<Player> getLeaderboard(RoomState state) {
        List<Player> list = new ArrayList<>(state.players.values());
        Collections.sort(list, new Comparator<Player>() {
            @Override
            public int compare(Player a, Player b) {
                int c = Integer.compare(b.vp, a.vp);
                if (c != 0) return c;
                return Integer.compare(b.conquests, a.conquests);
            }
        });
        return list;
    }

    public static String getTitleBadge(Player target, List<Player> ranked) {
        if (ranked.isEmpty()) return "\uD83C\uDF1F Stratejist";
        if (target.id.equals(ranked.get(0).id)) return "\uD83D\uDC51 Büyük İmparator";

        Player topConq = ranked.get(0);
        Player topDef = ranked.get(0);
        Player topSup = ranked.get(0);
        for (Player p : ranked) {
            if (p.conquests > topConq.conquests) topConq = p;
            if (p.defensesWon > topDef.defensesWon) topDef = p;
            if (p.supportsGiven > topSup.supportsGiven) topSup = p;
        }

        if (target.conquests > 0 && target.id.equals(topConq.id)) return "\uD83D\uDD25 Fetih Mareşali";
        if (target.supportsGiven > 0 && target.id.equals(topSup.id)) return "\u2B50 Gölge Diplomat";
        if (target.defensesWon > 0 && target.id.equals(topDef.id)) return "\uD83C\uDFF0 Demir Duvar";
        return "\uD83C\uDF1F Baş Stratejist";
    }

    private static String playerName(RoomState state, String playerId) {
        if (playerId == null || playerId.isEmpty()) return "Tarafsız";
        Player p = state.players.get(playerId);
        return p != null ? (p.getEmblem() + " " + p.name) : "Hanedan";
    }
}
