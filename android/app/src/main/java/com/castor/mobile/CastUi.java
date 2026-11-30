package com.castor.mobile;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.Editable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Castor connection and remote-control surfaces.
 *
 * The layout follows the user's mobile references: PIN entry first, two equal
 * discovery columns for Chromecast/DLNA, and one primary action at the bottom.
 * Theme colors remain entirely owned by ThemePalette.
 */
public final class CastUi {
    private static int PANEL;
    private static int PANEL_LIGHT;
    private static int TEXT;
    private static int MUTED;
    private static int ACCENT;
    private static int BG;
    private static int OUTLINE;

    private CastUi() { }

    private static void applyPalette(Activity a) {
        ThemePalette.apply(a);
        PANEL = ThemePalette.PANEL;
        PANEL_LIGHT = ThemePalette.PANEL_LIGHT;
        TEXT = ThemePalette.TEXT;
        MUTED = ThemePalette.MUTED;
        ACCENT = ThemePalette.ACCENT;
        BG = ThemePalette.BG;
        OUTLINE = ThemePalette.OUTLINE;
    }

    public static void show(final Activity a, final MediaItem item, final long startMs) {
        applyPalette(a);
        if (item != null && Build.VERSION.SDK_INT >= 33
                && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 8872);
        }

        final CastManager cm = CastManager.get(a);
        if (item == null) {
            if (cm.isActive()) showControls(a);
            else Toast.makeText(a, "Nenhuma transmissão ativa", Toast.LENGTH_SHORT).show();
            return;
        }

        final boolean canUseReceiver = !"PÁGINA".equalsIgnoreCase(item.type)
                && !"IMAGEM".equalsIgnoreCase(item.type);
        final Store store = new Store(a);
        final CastDevice[] selectedDevice = new CastDevice[1];
        final Button[] selectedButton = new Button[1];
        final boolean[] receiverReady = new boolean[1];
        final boolean[] receiverAuthorized = new boolean[1];
        final boolean[] receiverFailed = new boolean[1];
        final AlertDialog[] dialog = new AlertDialog[1];

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 18), dp(a, 14), dp(a, 18), dp(a, 14));
        root.setBackground(rounded(PANEL, dp(a, 28), OUTLINE));

        LinearLayout heading = new LinearLayout(a);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = text(a, "CONEXÃO", 27, TEXT, true);
        title.setGravity(Gravity.CENTER);
        heading.addView(title, new LinearLayout.LayoutParams(0, dp(a, 42), 1f));
        TextView close = text(a, "×", 30, MUTED, true);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("Fechar conexão");
        heading.addView(close, new LinearLayout.LayoutParams(dp(a, 42), dp(a, 42)));
        root.addView(heading);

        TextView instruction = text(a, canUseReceiver
                ? "INSIRA O CÓDIGO QUE APARECE NA SUA TV"
                : "ESCOLHA UM DISPOSITIVO PARA TRANSMITIR", 15, TEXT, true);
        instruction.setGravity(Gravity.CENTER);
        instruction.setPadding(dp(a, 8), dp(a, 12), dp(a, 8), dp(a, 10));
        root.addView(instruction);

        final EditText pinInput = new EditText(a);
        pinInput.setSingleLine(true);
        pinInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        pinInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4)});
        pinInput.setTextSize(28);
        pinInput.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        pinInput.setTextColor(TEXT);
        pinInput.setHintTextColor(MUTED);
        pinInput.setHint("— —  — —");
        pinInput.setGravity(Gravity.CENTER);
        pinInput.setLetterSpacing(0.20f);
        pinInput.setPadding(dp(a, 12), dp(a, 8), dp(a, 12), dp(a, 8));
        pinInput.setBackground(rounded(PANEL_LIGHT, dp(a, 14), OUTLINE));
        root.addView(pinInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 64)));
        if (!canUseReceiver) pinInput.setVisibility(View.GONE);

        final TextView receiverStatus = text(a, canUseReceiver
                ? "Inicie o Castor Receiver na TV. O PIN aparecerá automaticamente."
                : "", 11, MUTED, false);
        receiverStatus.setGravity(Gravity.CENTER);
        receiverStatus.setPadding(dp(a, 5), dp(a, 7), dp(a, 5), dp(a, 2));
        if (canUseReceiver) root.addView(receiverStatus);

        LinearLayout altHeading = new LinearLayout(a);
        altHeading.setGravity(Gravity.CENTER);
        TextView orText = text(a, "OU TENTE:", 17, TEXT, true);
        orText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams orLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 38));
        orLp.topMargin = dp(a, 7);
        root.addView(orText, orLp);

        final LinearLayout chromeList = new LinearLayout(a);
        chromeList.setOrientation(LinearLayout.VERTICAL);
        final LinearLayout dlnaList = new LinearLayout(a);
        dlnaList.setOrientation(LinearLayout.VERTICAL);

        LinearLayout columns = new LinearLayout(a);
        columns.setOrientation(LinearLayout.HORIZONTAL);
        columns.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams columnsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        columnsLp.topMargin = dp(a, 4);
        root.addView(columns, columnsLp);

        LinearLayout chromeColumn = buildDeviceColumn(a, "ChromeCast", chromeList);
        LinearLayout dlnaColumn = buildDeviceColumn(a, "DLNA", dlnaList);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colLp.rightMargin = dp(a, 6);
        columns.addView(chromeColumn, colLp);
        LinearLayout.LayoutParams col2Lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        col2Lp.leftMargin = dp(a, 6);
        columns.addView(dlnaColumn, col2Lp);

        LinearLayout footer = new LinearLayout(a);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 38));
        footerLp.topMargin = dp(a, 6);
        root.addView(footer, footerLp);

        final TextView searchStatus = text(a, "Procurando dispositivos…", 10, MUTED, false);
        footer.addView(searchStatus, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = text(a, "ATUALIZAR ↻", 11, ACCENT, true);
        refresh.setGravity(Gravity.CENTER);
        refresh.setPadding(dp(a, 8), dp(a, 7), dp(a, 8), dp(a, 7));
        footer.addView(refresh);

        final Button connect = button(a, "CONECTAR", PANEL_LIGHT, TEXT, 19);
        connect.setEnabled(false);
        LinearLayout.LayoutParams connectLp = new LinearLayout.LayoutParams(
                (int) (a.getResources().getDisplayMetrics().widthPixels * 0.70f), dp(a, 60));
        connectLp.gravity = Gravity.CENTER_HORIZONTAL;
        connectLp.topMargin = dp(a, 12);
        root.addView(connect, connectLp);

        TextView note = text(a, "O PIN é digitado somente no celular. TV e celular precisam estar na mesma rede local.", 10, MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(a, 8), dp(a, 8), dp(a, 8), 0);
        root.addView(note);

        ScrollView scroll = new ScrollView(a);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.addView(root);

        dialog[0] = new AlertDialog.Builder(a, ThemePalette.dialogTheme(a))
                .setView(scroll)
                .create();
        dialog[0].setCancelable(true);
        dialog[0].setOnDismissListener(d -> {
            cm.setDevicesListener(null);
            if (!receiverAuthorized[0] && cm.activeDevice() != null
                    && cm.activeDevice().kind == CastDevice.CASTOR_RECEIVER) {
                cm.stop();
            }
            if (!cm.isActive()) cm.setStateListener(null);
        });
        dialog[0].show();
        Window window = dialog[0].getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(a.getResources().getDisplayMetrics().widthPixels - dp(a, 24),
                    Math.min(a.getResources().getDisplayMetrics().heightPixels - dp(a, 48),
                            dp(a, 760)));
            window.setGravity(Gravity.CENTER);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.dimAmount = 0.58f;
            window.setAttributes(attrs);
        }
        close.setOnClickListener(v -> dialog[0].dismiss());

        Runnable updateConnect = () -> {
            boolean hasPin = canUseReceiver && pinInput.getText().length() == 4;
            boolean hasDevice = selectedDevice[0] != null;
            connect.setEnabled(hasPin || hasDevice);
            if (hasPin) connect.setText("CONECTAR");
            else if (hasDevice) connect.setText("CONECTAR");
            else connect.setText("CONECTAR");
            connect.setAlpha(connect.isEnabled() ? 1f : 0.55f);
        };
        pinInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) {
                if (s.length() == 4) {
                    pinInput.clearFocus();
                }
                updateConnect.run();
            }
            @Override public void afterTextChanged(Editable e) { }
        });
        pinInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) selectedDevice[0] = null;
            updateConnect.run();
        });

        Runnable renderLists = () -> {
            chromeList.removeAllViews();
            dlnaList.removeAllViews();
            selectedButton[0] = null;
            List<CastDevice> chromecasts = new ArrayList<>();
            List<CastDevice> dlna = new ArrayList<>();
            for (CastDevice d : cm.devices()) {
                if (d.kind == CastDevice.CHROMECAST) chromecasts.add(d);
                else if (d.kind == CastDevice.DLNA || d.kind == CastDevice.REMOTE) dlna.add(d);
            }
            addDeviceRows(a, chromeList, chromecasts, selectedDevice, selectedButton, () -> {
                pinInput.setText("");
                updateConnect.run();
            }, () -> { });
            addDeviceRows(a, dlnaList, dlna, selectedDevice, selectedButton, () -> {
                pinInput.setText("");
                updateConnect.run();
            }, () -> { });
            if (chromecasts.isEmpty()) addEmpty(a, chromeList, cmIsSearching(cm) ? "Buscando…" : "Nenhum dispositivo");
            if (dlna.isEmpty()) addEmpty(a, dlnaList, cmIsSearching(cm) ? "Buscando…" : "Nenhum dispositivo");
            updateConnect.run();
        };

        cm.setDevicesListener((devices, searching) -> {
            searchStatus.setText(devices.isEmpty()
                    ? (searching ? "Procurando na rede Wi-Fi…" : "Nenhum dispositivo encontrado")
                    : (searching ? devices.size() + " encontrado(s) · buscando mais…" : devices.size() + " dispositivo(s) encontrado(s)"));
            renderLists.run();
        });
        cm.setStateListener(new CastManager.StateListener() {
            @Override public void onState(String state, long posMs, long durMs) { }
            @Override public void onMessage(String message) {
                if (!a.isFinishing()) Toast.makeText(a, message, Toast.LENGTH_LONG).show();
            }
        });

        refresh.setOnClickListener(v -> {
            searchStatus.setText("Atualizando dispositivos…");
            cm.discover();
        });

        connect.setOnClickListener(v -> {
            if (selectedDevice[0] != null) {
                CastDevice target = selectedDevice[0];
                receiverAuthorized[0] = false;
                cm.setDevicesListener(null);
                dialog[0].dismiss();
                cm.cast(target, item, startMs);
                Toast.makeText(a, "Enviando para " + target.name + "…", Toast.LENGTH_SHORT).show();
                showControlsSoon(a);
                return;
            }
            String pin = pinInput.getText().toString().trim();
            if (pin.length() != 4) {
                Toast.makeText(a, "Digite os quatro números exibidos na TV.", Toast.LENGTH_SHORT).show();
                return;
            }
            String error = cm.authorizeTvReceiver(pin);
            if (error == null || error.isEmpty()) {
                receiverAuthorized[0] = true;
                Toast.makeText(a, "TV autorizada. Iniciando reprodução…", Toast.LENGTH_SHORT).show();
                dialog[0].dismiss();
                showControlsSoon(a);
            } else {
                receiverStatus.setText(error);
                Toast.makeText(a, error, Toast.LENGTH_LONG).show();
            }
        });

        cm.discover();
        if (canUseReceiver) {
            cm.startTvReceiver(item, startMs, new CastManager.ReceiverReadyListener() {
                @Override public void onReady(TvReceiverBridge.ConnectionInfo info) {
                    receiverReady[0] = true;
                    receiverStatus.setText("Aguardando a TV encontrar o celular e exibir o PIN.");
                }
                @Override public void onError(String message) {
                    receiverFailed[0] = true;
                    receiverStatus.setText("Castor Receiver indisponível: " + message);
                }
            });
        }
    }

    private interface RowSelectionChanged { void changed(); }
    private interface RenderPlaceholder { void render(); }

    private static LinearLayout buildDeviceColumn(Activity a, String heading, LinearLayout list) {
        LinearLayout column = new LinearLayout(a);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(a, 7), dp(a, 7), dp(a, 7), dp(a, 7));
        column.setBackground(rounded(PANEL_LIGHT, dp(a, 12), OUTLINE));
        TextView label = text(a, heading, 15, TEXT, true);
        label.setGravity(Gravity.CENTER);
        label.setBackground(rounded(PANEL, dp(a, 24), OUTLINE));
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 42));
        column.addView(label, labelLp);
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listLp.topMargin = dp(a, 7);
        column.addView(list, listLp);
        return column;
    }

    private static void addDeviceRows(Activity a, LinearLayout container, List<CastDevice> devices,
                                      CastDevice[] selected, Button[] selectedButton,
                                      RowSelectionChanged onSelected, RenderPlaceholder ignored) {
        for (CastDevice device : devices) {
            boolean active = selected[0] != null && selected[0].id.equals(device.id);
            Button row = button(a, (active ? "✓  " : "") + device.name, active ? ACCENT : PANEL,
                    active ? ThemePalette.ON_ACCENT : TEXT, 12);
            row.setAllCaps(false);
            row.setGravity(Gravity.CENTER);
            row.setPadding(dp(a, 3), 0, dp(a, 3), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 42));
            lp.bottomMargin = dp(a, 5);
            container.addView(row, lp);
            if (active) selectedButton[0] = row;
            row.setOnClickListener(v -> {
                Button previous = selectedButton[0];
                boolean deselect = selected[0] != null && selected[0].id.equals(device.id);
                if (previous != null) {
                    String previousLabel = previous.getText().toString().replace("✓  ", "");
                    previous.setText(previousLabel);
                    previous.setBackground(rounded(PANEL, dp(a, 12), OUTLINE));
                    previous.setTextColor(TEXT);
                }
                if (deselect) {
                    selected[0] = null;
                    selectedButton[0] = null;
                } else {
                    selected[0] = device;
                    selectedButton[0] = row;
                    row.setText("✓  " + device.name);
                    row.setBackground(rounded(ACCENT, dp(a, 12), OUTLINE));
                    row.setTextColor(ThemePalette.ON_ACCENT);
                }
                onSelected.changed();
            });
        }
    }

    private static void addEmpty(Activity a, LinearLayout container, String message) {
        TextView empty = text(a, message, 10, MUTED, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(a, 3), dp(a, 14), dp(a, 3), dp(a, 14));
        container.addView(empty, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static boolean cmIsSearching(CastManager cm) {
        return cm.devices().isEmpty();
    }

    private static void showControlsSoon(final Activity a) {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!a.isFinishing() && !a.isDestroyed()) showControls(a);
        }, 900);
    }

    public static void showControls(final Activity a) {
        applyPalette(a);
        final CastManager cm = CastManager.get(a);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 14));
        root.setBackground(rounded(PANEL, dp(a, 28), OUTLINE));

        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(a, "CONTROLE DA TV", 19, TEXT, true);
        top.addView(title, new LinearLayout.LayoutParams(0, dp(a, 34), 1f));
        TextView close = text(a, "×", 28, MUTED, true);
        close.setGravity(Gravity.CENTER);
        top.addView(close, new LinearLayout.LayoutParams(dp(a, 38), dp(a, 38)));
        root.addView(top);

        MediaItem initialItem = cm.activeItem();
        CastDevice initialDevice = cm.activeDevice();
        final TextView mediaTitle = text(a, initialItem == null ? "Transmissão" : initialItem.title,
                15, TEXT, true);
        mediaTitle.setMaxLines(2);
        mediaTitle.setPadding(0, dp(a, 5), 0, 0);
        root.addView(mediaTitle);
        final TextView destination = text(a,
                initialDevice == null ? "Conectando…" : "EM: " + initialDevice.name,
                11, MUTED, false);
        destination.setPadding(0, 0, 0, dp(a, 9));
        root.addView(destination);

        LinearLayout preview = new LinearLayout(a);
        preview.setOrientation(LinearLayout.VERTICAL);
        preview.setGravity(Gravity.CENTER);
        preview.setBackground(rounded(PANEL_LIGHT, dp(a, 18), OUTLINE));
        preview.setPadding(dp(a, 12), dp(a, 16), dp(a, 12), dp(a, 16));
        TextView previewIcon = text(a, "▶", 30, ACCENT, true);
        previewIcon.setGravity(Gravity.CENTER);
        preview.addView(previewIcon);
        TextView previewLabel = text(a, "REPRODUZINDO NA TV", 11, MUTED, true);
        previewLabel.setGravity(Gravity.CENTER);
        preview.addView(previewLabel);
        LinearLayout.LayoutParams previewLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 104));
        previewLp.bottomMargin = dp(a, 12);
        root.addView(preview, previewLp);

        LinearLayout featureGrid = new LinearLayout(a);
        featureGrid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout firstRow = new LinearLayout(a);
        LinearLayout secondRow = new LinearLayout(a);
        featureGrid.addView(firstRow);
        LinearLayout.LayoutParams secondRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secondRowLp.topMargin = dp(a, 8);
        featureGrid.addView(secondRow, secondRowLp);
        addFeature(a, firstRow, "LEGENDAS", () -> showTrackUnavailable(a, "Legendas"));
        addFeature(a, firstRow, "VOLUME", () -> showVolume(a, cm));
        addFeature(a, secondRow, "ÁUDIO", () -> showTrackUnavailable(a, "Áudio"));
        addFeature(a, secondRow, "FILA", () -> showQueue(a, cm));
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridLp.bottomMargin = dp(a, 12);
        root.addView(featureGrid, gridLp);

        final TextView time = text(a, "00:00 / --:--", 11, TEXT, false);
        time.setGravity(Gravity.CENTER);
        root.addView(time);
        final SeekBar seek = new SeekBar(a);
        seek.setMax(1000);
        seek.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        seek.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        root.addView(seek);
        final boolean[] dragging = new boolean[1];
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser && cm.lastDur() > 0) {
                    time.setText(fmt(cm.lastDur() * progress / 1000L) + " / " + fmt(cm.lastDur()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { dragging[0] = true; }
            @Override public void onStopTrackingTouch(SeekBar s) {
                dragging[0] = false;
                cm.seekTo(s.getProgress() * cm.lastDur() / 1000L);
            }
        });

        LinearLayout controls = new LinearLayout(a);
        controls.setGravity(Gravity.CENTER);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams controlsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 58));
        controlsLp.topMargin = dp(a, 8);
        root.addView(controls, controlsLp);
        Button restart = smallControl(a, "↶");
        Button back = smallControl(a, "−10s");
        Button play = smallControl(a, "Ⅱ");
        Button forward = smallControl(a, "+10s");
        Button next = smallControl(a, "▶|");
        Button[] buttons = {restart, back, play, forward, next};
        for (int i = 0; i < buttons.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    i == 2 ? dp(a, 56) : dp(a, 48), i == 2 ? 1.18f : 1f);
            lp.leftMargin = dp(a, 3);
            lp.rightMargin = dp(a, 3);
            controls.addView(buttons[i], lp);
        }
        restart.setOnClickListener(v -> cm.seekTo(0L));
        back.setOnClickListener(v -> cm.seekBy(-10_000L));
        play.setOnClickListener(v -> cm.togglePlayPause());
        forward.setOnClickListener(v -> cm.seekBy(10_000L));
        next.setOnClickListener(v -> showQueue(a, cm));

        TextView stop = text(a, "PARAR TRANSMISSÃO", 11, ACCENT, true);
        stop.setGravity(Gravity.CENTER);
        stop.setPadding(0, dp(a, 12), 0, dp(a, 2));
        root.addView(stop);

        final boolean[] closed = new boolean[1];
        final AlertDialog dlg = new AlertDialog.Builder(a, ThemePalette.dialogTheme(a))
                .setView(root)
                .create();
        dlg.show();
        Window window = dlg.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(a.getResources().getDisplayMetrics().widthPixels - dp(a, 24),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams attrs = window.getAttributes();
            attrs.y = dp(a, 12);
            attrs.dimAmount = 0.54f;
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setAttributes(attrs);
        }
        close.setOnClickListener(v -> dlg.dismiss());
        stop.setOnClickListener(v -> {
            cm.stop();
            dlg.dismiss();
        });

        cm.setStateListener(new CastManager.StateListener() {
            @Override public void onState(String state, long posMs, long durMs) {
                if (!a.isFinishing()) {
                    CastDevice device = cm.activeDevice();
                    MediaItem item = cm.activeItem();
                    if (device != null) destination.setText("EM: " + device.name);
                    if (item != null) mediaTitle.setText(item.title);
                    if (durMs > 0) {
                        time.setText(fmt(posMs) + " / " + fmt(durMs));
                        if (!dragging[0]) seek.setProgress((int) Math.min(1000L, posMs * 1000L / durMs));
                    }
                    play.setText(state != null && state.toUpperCase(Locale.ROOT).startsWith("PLAY") ? "Ⅱ" : "▶");
                }
            }
            @Override public void onMessage(String message) {
                if (!a.isFinishing()) Toast.makeText(a, message, Toast.LENGTH_LONG).show();
            }
        });
        dlg.setOnDismissListener(d -> cm.setStateListener(null));
    }

    private static void addFeature(Activity a, LinearLayout row, String label, Runnable action) {
        Button item = button(a, label, PANEL_LIGHT, TEXT, 14);
        item.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 48), 1f);
        lp.leftMargin = dp(a, 4);
        lp.rightMargin = dp(a, 4);
        row.addView(item, lp);
        item.setOnClickListener(v -> action.run());
    }

    private static void showTrackUnavailable(Activity a, String feature) {
        Toast.makeText(a, feature + " ainda depende do suporte de faixas do dispositivo receptor.", Toast.LENGTH_LONG).show();
    }

    private static void showVolume(Activity a, CastManager cm) {
        if (!cm.supportsVolume()) {
            Toast.makeText(a, "Este dispositivo não permite controle de volume pelo Castor.", Toast.LENGTH_LONG).show();
            return;
        }
        if (!cm.supportsAbsoluteVolume()) {
            new AlertDialog.Builder(a, ThemePalette.dialogTheme(a))
                    .setTitle("VOLUME DA TV")
                    .setMessage("Use os botões físicos de volume do celular para aumentar ou diminuir o volume da televisão. Os ajustes são enviados diretamente ao receptor.")
                    .setPositiveButton("ENTENDI", null)
                    .show();
            return;
        }
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(a, 18), dp(a, 8), dp(a, 18), dp(a, 8));
        TextView label = text(a, "Volume da TV · " + Math.round(cm.volumeLevel() * 100f) + "%", 13, TEXT, true);
        box.addView(label);
        SeekBar volume = new SeekBar(a);
        volume.setMax(100);
        volume.setProgress(Math.round(cm.volumeLevel() * 100f));
        volume.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        volume.setThumbTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        box.addView(volume);
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (fromUser) label.setText("Volume da TV · " + progress + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { cm.setVolume(s.getProgress() / 100f); }
        });
        new AlertDialog.Builder(a, ThemePalette.dialogTheme(a))
                .setTitle("VOLUME")
                .setView(box)
                .setPositiveButton("FECHAR", null)
                .show();
    }

    private static void showQueue(Activity a, CastManager cm) {
        Store store = new Store(a);
        List<MediaItem> items = store.queue();
        MediaItem current = cm.activeItem();
        if (current != null) {
            boolean found = false;
            for (MediaItem item : items) if (item.url.equals(current.url)) found = true;
            if (!found) items.add(0, current);
        }
        if (items.isEmpty()) {
            Toast.makeText(a, "A fila está vazia. Adicione vídeos pelo navegador.", Toast.LENGTH_LONG).show();
            return;
        }
        String[] labels = new String[items.size()];
        for (int i = 0; i < items.size(); i++) {
            MediaItem item = items.get(i);
            labels[i] = (current != null && current.url.equals(item.url) ? "▶  " : "") + item.title;
        }
        final List<MediaItem> snapshot = new ArrayList<>(items);
        new AlertDialog.Builder(a, ThemePalette.dialogTheme(a))
                .setTitle("FILA DE REPRODUÇÃO")
                .setItems(labels, (dialog, which) -> {
                    CastDevice device = cm.activeDevice();
                    MediaItem chosen = snapshot.get(which);
                    if (device == null) return;
                    if (device.kind == CastDevice.CASTOR_RECEIVER) {
                        Toast.makeText(a, "A troca de itens no receptor Castor será habilitada junto com a fila sincronizada.", Toast.LENGTH_LONG).show();
                    } else {
                        cm.cast(device, chosen, 0L);
                    }
                })
                .setNegativeButton("FECHAR", null)
                .show();
    }

    private static Button smallControl(Activity a, String label) {
        Button b = button(a, label, PANEL_LIGHT, TEXT, 14);
        b.setAllCaps(false);
        return b;
    }

    private static String fmt(long ms) {
        long s = Math.max(0L, ms) / 1000L;
        return String.format(Locale.ROOT, "%d:%02d", s / 60L, s % 60L);
    }

    private static GradientDrawable rounded(int color, int radius, int stroke) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        shape.setStroke(dpPx(radius), stroke);
        return shape;
    }

    private static int dpPx(int radius) { return Math.max(1, radius / 28); }

    private static int dp(Activity a, float value) {
        return (int) (value * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static TextView text(Activity a, String value, float size, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private static Button button(Activity a, String label, int bg, int fg, float size) {
        Button b = new Button(a);
        b.setText(label);
        b.setTextColor(fg);
        b.setTextSize(size);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setAllCaps(false);
        b.setPadding(dp(a, 6), dp(a, 2), dp(a, 6), dp(a, 2));
        b.setBackground(rounded(bg, dp(a, 28), OUTLINE));
        return b;
    }
}
