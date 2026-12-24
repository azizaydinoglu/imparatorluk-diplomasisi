package com.imparatorluk.oyun;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.imparatorluk.oyun.EmpireModels.Order;
import com.imparatorluk.oyun.EmpireModels.Player;
import com.imparatorluk.oyun.EmpireModels.RegionState;
import com.imparatorluk.oyun.EmpireModels.RoomState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Zengin grafikli 15 bolgelik Imparatorluk Kita Haritasi:
 * - Pusula gulu, okyanus izgarasi, kita kiyi seridi, dag zirveleri ve ormanlar
 * - Her bolge icin ozel cizilmis kale / baskent / altin taht mimarisi
 * - Hareketli kirmizi saldiri oklari, altin destek isinlari, mavi kalkan kubbeleri
 */
public class EmpireMapView extends View {

    public interface OnRegionTapListener {
        void onRegionTapped(int regionId);
    }

    private final float[][] nodeCoords = new float[EmpireModels.REGION_COUNT][2];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final DashPathEffect supportDash = new DashPathEffect(new float[]{12f, 8f}, 0f);

    private RoomState roomState = null;
    private String myPlayerId = "";
    private int selectedRegionId = -1;
    private String pendingOrderMode = ""; // "", "ATTACK", "SUPPORT"
    private Map<Integer, Order> draftOrders = new HashMap<>();

    private OnRegionTapListener tapListener;
    private float animTime = 0f;
    private boolean animating = false;
    private int lastW = 0, lastH = 0;
    private Shader seaShader = null;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!animating) return;
            animTime += 0.06f;
            if (animTime > 6280f) animTime = 0f;
            invalidate();
            postDelayed(this, 36); // ~28 FPS akici ve hafif
        }
    };

    public EmpireMapView(Context context) {
        super(context);
        init();
    }

    public EmpireMapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public EmpireMapView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);

        // 0: Merkez Taht
        nodeCoords[0][0] = 0.50f;
        nodeCoords[0][1] = 0.50f;

        // 1..7: Ic halka (7 esit aci)
        for (int i = 0; i < 7; i++) {
            double ang = -Math.PI / 2.0 + (2.0 * Math.PI * i) / 7.0;
            nodeCoords[1 + i][0] = 0.50f + (float) Math.cos(ang) * 0.225f;
            nodeCoords[1 + i][1] = 0.50f + (float) Math.sin(ang) * 0.245f;
        }

        // 8..14: Dis halka Baskentler (ic halkanin arasina simetrik kaydirilmis)
        for (int i = 0; i < 7; i++) {
            double ang = -Math.PI / 2.0 - (Math.PI / 7.0) + (2.0 * Math.PI * i) / 7.0;
            nodeCoords[8 + i][0] = 0.50f + (float) Math.cos(ang) * 0.425f;
            nodeCoords[8 + i][1] = 0.50f + (float) Math.sin(ang) * 0.420f;
        }
    }

    public void setOnRegionTapListener(OnRegionTapListener l) {
        this.tapListener = l;
    }

    public void setMapData(RoomState state, String playerId, int selectedId,
                           String pendingMode, Map<Integer, Order> drafts) {
        this.roomState = state;
        this.myPlayerId = playerId != null ? playerId : "";
        this.selectedRegionId = selectedId;
        this.pendingOrderMode = pendingMode != null ? pendingMode : "";
        this.draftOrders = drafts != null ? new HashMap<>(drafts) : new HashMap<Integer, Order>();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animating = true;
        removeCallbacks(tickRunnable);
        post(tickRunnable);
    }

    @Override
    protected void onDetachedFromWindow() {
        animating = false;
        removeCallbacks(tickRunnable);
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return true;
            float tx = event.getX();
            float ty = event.getY();
            float hitR = Math.min(w, h) * 0.085f;

            int bestId = -1;
            float bestDist = hitR * hitR;
            for (int i = 0; i < EmpireModels.REGION_COUNT; i++) {
                float nx = nodeCoords[i][0] * w;
                float ny = nodeCoords[i][1] * h;
                float d2 = (tx - nx) * (tx - nx) + (ty - ny) * (ty - ny);
                if (d2 <= bestDist) {
                    bestDist = d2;
                    bestId = i;
                }
            }
            if (bestId != -1 && tapListener != null) {
                tapListener.onRegionTapped(bestId);
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (w != lastW || h != lastH || seaShader == null) {
            lastW = w;
            lastH = h;
            seaShader = new LinearGradient(0, 0, w, h,
                    Color.rgb(10, 20, 38), Color.rgb(15, 31, 56), Shader.TileMode.CLAMP);
        }

        // 1. Koyu Kraliyet Okyanus Arka Plani + Enlem/Boylam Cizgileri
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(seaShader);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, 20f, 20f, paint);
        paint.setShader(null);

        drawNauticalGrid(canvas, w, h);

        // 2. Kita Kara Parcasi + Kiyi Kopugu + Daglar & Ormanlar
        drawContinentTerrain(canvas, w, h);

        // 3. Altin Pusula Gulu (Sol Ust Kose)
        drawCompassRose(canvas, w * 0.075f, h * 0.12f, Math.min(w, h) * 0.065f);

        // 4. Bolgeler Arasi Stratejik Yollar
        drawRoads(canvas, w, h);

        // 5. Emir Oklari (PLANNING'de kendi taslaklarin, RESOLVE'da herkesin oklari!)
        if (roomState != null) {
            if ("RESOLVE".equals(roomState.phase)) {
                drawOrderArrows(canvas, w, h, roomState.resolvedOrders, true);
            } else if ("PLANNING".equals(roomState.phase)) {
                drawOrderArrows(canvas, w, h, new ArrayList<>(draftOrders.values()), false);
            }
        }

        // 6. 15 Bolge Kalesi / Baskenti / Tahti
        float baseR = Math.min(w, h) * 0.062f;
        for (int i = 0; i < EmpireModels.REGION_COUNT; i++) {
            drawRegionNode(canvas, i, nodeCoords[i][0] * w, nodeCoords[i][1] * h, baseR);
        }
    }

    private void drawNauticalGrid(Canvas canvas, int w, int h) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(Color.argb(35, 201, 162, 77));
        for (int i = 1; i < 8; i++) {
            float x = (w * i) / 8f;
            canvas.drawLine(x, 0, x, h, paint);
        }
        for (int j = 1; j < 6; j++) {
            float y = (h * j) / 6f;
            canvas.drawLine(0, y, w, y, paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawContinentTerrain(Canvas canvas, int w, int h) {
        // Kiyi pariltisi
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(45, 56, 189, 248));
        rect.set(w * 0.04f, h * 0.04f, w * 0.96f, h * 0.96f);
        canvas.drawOval(rect, paint);

        // Koyu zeytin-tas kita zemini
        paint.setColor(Color.rgb(24, 34, 48));
        rect.set(w * 0.06f, h * 0.06f, w * 0.94f, h * 0.94f);
        canvas.drawOval(rect, paint);

        // Kiyi altin cerceve
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.argb(95, 201, 162, 77));
        canvas.drawOval(rect, paint);

        // Ic plato halkasi
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(30, 42, 58));
        rect.set(w * 0.21f, h * 0.20f, w * 0.79f, h * 0.80f);
        canvas.drawOval(rect, paint);

        // Dekoratif Dag Zirveleri
        drawMountainCluster(canvas, w * 0.34f, h * 0.33f, Math.min(w, h) * 0.032f);
        drawMountainCluster(canvas, w * 0.66f, h * 0.34f, Math.min(w, h) * 0.032f);
        drawMountainCluster(canvas, w * 0.35f, h * 0.68f, Math.min(w, h) * 0.030f);
        drawMountainCluster(canvas, w * 0.65f, h * 0.68f, Math.min(w, h) * 0.030f);

        // Dekoratif Orman Kumesi
        drawPineCluster(canvas, w * 0.18f, h * 0.47f, Math.min(w, h) * 0.022f);
        drawPineCluster(canvas, w * 0.82f, h * 0.51f, Math.min(w, h) * 0.022f);
        drawPineCluster(canvas, w * 0.50f, h * 0.86f, Math.min(w, h) * 0.022f);
    }

    private void drawMountainCluster(Canvas canvas, float cx, float cy, float sz) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(52, 66, 88));
        drawTriangle(canvas, cx - sz * 0.7f, cy + sz * 0.3f, sz * 0.9f, sz);
        drawTriangle(canvas, cx + sz * 0.6f, cy + sz * 0.3f, sz * 0.8f, sz * 0.9f);
        paint.setColor(Color.rgb(72, 90, 118));
        drawTriangle(canvas, cx, cy, sz * 1.15f, sz * 1.25f);
        // Kar zirvesi
        paint.setColor(Color.argb(150, 226, 232, 240));
        drawTriangle(canvas, cx, cy - sz * 0.55f, sz * 0.42f, sz * 0.45f);
    }

    private void drawPineCluster(Canvas canvas, float cx, float cy, float sz) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(26, 74, 58));
        drawTriangle(canvas, cx - sz, cy + sz * 0.2f, sz * 0.7f, sz * 1.1f);
        drawTriangle(canvas, cx + sz, cy + sz * 0.2f, sz * 0.7f, sz * 1.1f);
        paint.setColor(Color.rgb(34, 98, 74));
        drawTriangle(canvas, cx, cy - sz * 0.1f, sz * 0.85f, sz * 1.3f);
    }

    private void drawTriangle(Canvas canvas, float cx, float cy, float halfW, float h) {
        path.reset();
        path.moveTo(cx, cy - h * 0.6f);
        path.lineTo(cx + halfW, cy + h * 0.4f);
        path.lineTo(cx - halfW, cy + h * 0.4f);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawCompassRose(Canvas canvas, float cx, float cy, float r) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(Color.argb(135, 226, 190, 107));
        canvas.drawCircle(cx, cy, r * 0.82f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(175, 226, 190, 107));
        path.reset();
        path.moveTo(cx, cy - r);
        path.lineTo(cx + r * 0.22f, cy - r * 0.22f);
        path.lineTo(cx + r, cy);
        path.lineTo(cx + r * 0.22f, cy + r * 0.22f);
        path.lineTo(cx, cy + r);
        path.lineTo(cx - r * 0.22f, cy + r * 0.22f);
        path.lineTo(cx - r, cy);
        path.lineTo(cx - r * 0.22f, cy - r * 0.22f);
        path.close();
        canvas.drawPath(path, paint);

        textPaint.setColor(Color.rgb(226, 190, 107));
        textPaint.setTextSize(r * 0.45f);
        canvas.drawText("K", cx, cy - r * 1.1f, textPaint);
    }

    private void drawRoads(Canvas canvas, int w, int h) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.argb(115, 160, 145, 105));
        for (int i = 0; i < EmpireModels.ADJACENCY.length; i++) {
            float x1 = nodeCoords[i][0] * w;
            float y1 = nodeCoords[i][1] * h;
            for (int nb : EmpireModels.ADJACENCY[i]) {
                if (nb > i) {
                    float x2 = nodeCoords[nb][0] * w;
                    float y2 = nodeCoords[nb][1] * h;
                    canvas.drawLine(x1, y1, x2, y2, paint);
                }
            }
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawOrderArrows(Canvas canvas, int w, int h, List<Order> orders, boolean isResolved) {
        if (orders == null) return;
        float nodeR = Math.min(w, h) * 0.062f;

        for (Order ord : orders) {
            if (ord.fromRegion < 0 || ord.fromRegion >= EmpireModels.REGION_COUNT) continue;
            float x1 = nodeCoords[ord.fromRegion][0] * w;
            float y1 = nodeCoords[ord.fromRegion][1] * h;

            if (("ATTACK".equals(ord.type) || "SUPPORT".equals(ord.type))
                    && ord.targetRegion >= 0 && ord.targetRegion < EmpireModels.REGION_COUNT) {
                float x2 = nodeCoords[ord.targetRegion][0] * w;
                float y2 = nodeCoords[ord.targetRegion][1] * h;

                float dx = x2 - x1;
                float dy = y2 - y1;
                float len = (float) Math.hypot(dx, dy);
                if (len < 1f) continue;

                float ux = dx / len;
                float uy = dy / len;
                float sx = x1 + ux * (nodeR * 0.9f);
                float sy = y1 + uy * (nodeR * 0.9f);
                float ex = x2 - ux * (nodeR * 1.15f);
                float ey = y2 - uy * (nodeR * 1.15f);

                boolean isAtk = "ATTACK".equals(ord.type);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(isAtk ? 6.5f : 5.0f);
                paint.setPathEffect(isAtk ? null : supportDash);

                int arrowCol;
                if (ord.cutOrFailed && isResolved) {
                    arrowCol = Color.argb(145, 160, 165, 185);
                } else if (isAtk) {
                    arrowCol = Color.rgb(239, 68, 68);
                } else {
                    arrowCol = Color.rgb(250, 204, 21);
                }
                paint.setColor(arrowCol);
                canvas.drawLine(sx, sy, ex, ey, paint);
                paint.setPathEffect(null);

                // Ok ucu
                paint.setStyle(Paint.Style.FILL);
                float head = 16f;
                float px = -uy;
                float py = ux;
                path.reset();
                path.moveTo(ex + ux * 6f, ey + uy * 6f);
                path.lineTo(ex - ux * head + px * (head * 0.55f), ey - uy * head + py * (head * 0.55f));
                path.lineTo(ex - ux * head - px * (head * 0.55f), ey - uy * head - py * (head * 0.55f));
                path.close();
                canvas.drawPath(path, paint);

                // Destek kesildiyse ortada carpı/simsek!
                if (ord.cutOrFailed && isResolved) {
                    textPaint.setColor(Color.rgb(255, 120, 120));
                    textPaint.setTextSize(26f);
                    canvas.drawText("\u26A1", (sx + ex) / 2f, (sy + ey) / 2f + 8f, textPaint);
                }
            } else if ("DEFEND".equals(ord.type)) {
                // Mavi savunma kalkan halkasi
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(5f);
                paint.setColor(Color.rgb(56, 189, 248));
                canvas.drawCircle(x1, y1, nodeR * 1.24f, paint);
                paint.setStyle(Paint.Style.FILL);
            } else if ("PRODUCE".equals(ord.type)) {
                // Yesil uretim halkasi
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(5f);
                paint.setColor(ord.cutOrFailed && isResolved ? Color.GRAY : Color.rgb(52, 211, 153));
                canvas.drawCircle(x1, y1, nodeR * 1.24f, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }

    private void drawRegionNode(Canvas canvas, int regionId, float cx, float cy, float baseR) {
        RegionState rs = roomState != null ? roomState.getRegion(regionId) : null;
        String ownerId = (rs != null && rs.ownerId != null) ? rs.ownerId : "";
        int army = (rs != null) ? rs.army : 1;

        Player owner = (roomState != null && !ownerId.isEmpty()) ? roomState.players.get(ownerId) : null;
        int houseColor = (owner != null) ? owner.getColor() : Color.rgb(115, 130, 158);
        boolean isMine = !myPlayerId.isEmpty() && myPlayerId.equals(ownerId);
        boolean isSelected = (regionId == selectedRegionId);

        boolean isValidTarget = !pendingOrderMode.isEmpty()
                && selectedRegionId >= 0
                && EmpireModels.areNeighbors(selectedRegionId, regionId);

        float r = (regionId == 0) ? baseR * 1.26f : (regionId <= 7 ? baseR * 1.02f : baseR * 0.96f);

        // Hedef secme modundaysa komsular parlasin!
        if (isValidTarget) {
            float pulse = 1.25f + 0.14f * (float) Math.sin(animTime * 3.0f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor("ATTACK".equals(pendingOrderMode)
                    ? Color.argb(115, 239, 68, 68)
                    : Color.argb(115, 250, 204, 21));
            canvas.drawCircle(cx, cy, r * pulse, paint);
        } else if (isSelected) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(110, 255, 255, 255));
            canvas.drawCircle(cx, cy, r * 1.32f, paint);
        } else if (isMine && roomState != null && "PLANNING".equals(roomState.phase) && !draftOrders.containsKey(regionId)) {
            // Henuz emir verilmemis kendi bolgelerin hafifce parlar!
            float glow = 1.15f + 0.08f * (float) Math.sin(animTime * 2.2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3.5f);
            paint.setColor(Color.argb(170, 255, 224, 100));
            canvas.drawCircle(cx, cy, r * glow, paint);
        }

        // Altigen kale tabani
        drawHexagon(canvas, cx, cy, r, Color.rgb(18, 25, 42), houseColor, isSelected ? 6f : (isMine ? 4.5f : 3f));

        // Ic mimari siluet (Taht / Kale / Baskent)
        drawNodeArchitecture(canvas, regionId, cx, cy, r, houseColor);

        // Ordu gucu rozeti (sag ust kose)
        float br = r * 0.44f;
        float bx = cx + r * 0.72f;
        float by = cy - r * 0.56f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(houseColor);
        canvas.drawCircle(bx, by, br, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.rgb(12, 16, 28));
        canvas.drawCircle(bx, by, br, paint);

        textPaint.setColor(Color.rgb(12, 16, 28));
        textPaint.setTextSize(br * 1.35f);
        canvas.drawText(String.valueOf(army), bx, by + br * 0.48f, textPaint);

        // VP rozeti (sol ust kose — sadece Taht ve Ic Kalelerde)
        int vp = EmpireModels.REGION_VP[regionId];
        if (vp >= 2) {
            float vr = r * 0.34f;
            float vx = cx - r * 0.72f;
            float vy = cy - r * 0.56f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(226, 190, 107));
            canvas.drawCircle(vx, vy, vr, paint);
            textPaint.setColor(Color.rgb(24, 16, 0));
            textPaint.setTextSize(vr * 1.15f);
            canvas.drawText("+" + vp, vx, vy + vr * 0.40f, textPaint);
        }

        // Bolge kisaltma adi (altta)
        String shortName = shortenName(EmpireModels.REGION_NAMES[regionId]);
        textPaint.setColor(Color.rgb(235, 240, 252));
        textPaint.setTextSize(Math.max(12f, r * 0.36f));
        canvas.drawText(shortName, cx, cy + r + textPaint.getTextSize() * 0.95f, textPaint);
    }

    private void drawNodeArchitecture(Canvas canvas, int regionId, float cx, float cy, float r, int tint) {
        paint.setStyle(Paint.Style.FILL);
        if (regionId == 0) {
            // Merkez Altin Taht Kalesi
            paint.setColor(Color.argb(95, 255, 201, 60));
            canvas.drawCircle(cx, cy, r * 0.72f, paint);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(r * 0.92f);
            canvas.drawText("\uD83D\uDC51", cx, cy + r * 0.32f, textPaint);
        } else {
            // Kale burcu silueti + Hanedan amblemi
            paint.setColor(Color.argb(65, Color.red(tint), Color.green(tint), Color.blue(tint)));
            rect.set(cx - r * 0.45f, cy - r * 0.15f, cx + r * 0.45f, cy + r * 0.45f);
            canvas.drawRect(rect, paint);
            // 3 kule disi
            canvas.drawRect(cx - r * 0.45f, cy - r * 0.34f, cx - r * 0.22f, cy - r * 0.12f, paint);
            canvas.drawRect(cx - r * 0.12f, cy - r * 0.34f, cx + r * 0.12f, cy - r * 0.12f, paint);
            canvas.drawRect(cx + r * 0.22f, cy - r * 0.34f, cx + r * 0.45f, cy - r * 0.12f, paint);

            RegionState rs = roomState != null ? roomState.getRegion(regionId) : null;
            Player owner = (rs != null && roomState != null && !rs.ownerId.isEmpty())
                    ? roomState.players.get(rs.ownerId) : null;
            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(r * 0.78f);
            if (owner != null) {
                canvas.drawText(owner.getEmblem(), cx, cy + r * 0.28f, textPaint);
            } else {
                canvas.drawText("\uD83C\uDFF0", cx, cy + r * 0.28f, textPaint);
            }
        }
    }

    private void drawHexagon(Canvas canvas, float cx, float cy, float r, int fill, int stroke, float strokeW) {
        path.reset();
        for (int i = 0; i < 6; i++) {
            double ang = Math.toRadians(60 * i - 30);
            float hx = cx + (float) Math.cos(ang) * r;
            float hy = cy + (float) Math.sin(ang) * r;
            if (i == 0) path.moveTo(hx, hy);
            else path.lineTo(hx, hy);
        }
        path.close();

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        canvas.drawPath(path, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(strokeW);
        paint.setColor(stroke);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private String shortenName(String name) {
        if (name.contains("Tahtı")) return "TAHT";
        if (name.endsWith(" Başkenti")) return name.replace(" Başkenti", "");
        return name;
    }
}
