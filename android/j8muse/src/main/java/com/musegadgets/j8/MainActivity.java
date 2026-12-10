package com.musegadgets.j8;

import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.os.*;
import android.text.InputType;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.UUID;

public final class MainActivity extends Activity implements LinkCore.Platform {
    private static final UUID SERVICE = UUID.fromString("7fdd3d1c-38ea-46cf-8b46-314ecf5f240c");
    private static final UUID RX = UUID.fromString("4d593029-28a2-4a6e-a1f0-3c2d5e8f9b01");
    private static final UUID TX = UUID.fromString("d75dc4ca-7b2b-4e9c-8f0a-1d2e3f4a5b6c");
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SecureRandom random = new SecureRandom();
    private PairingStore store;
    private BluetoothGattServer server;
    private BluetoothLeAdvertiser advertiser;
    private AdvertiseCallback advertisement;
    private BluetoothGattCharacteristic tx;
    private BluetoothDevice peer;
    private boolean subscribed, sending;
    private int generation;
    private long core;
    private TextView status;
    private EditText token;
    private Button confirm;
    private String deviceName = "MuseGadget-J8";
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (core == 0) return;
            LinkCore.poll(core, SystemClock.elapsedRealtime());
            handler.postDelayed(this, 40);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PairingStore(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(32, 40, 32, 32);
        TextView title = new TextView(this);
        title.setText("Muse Gadget J8 · Pareamento");
        title.setTextSize(22);
        page.addView(title);
        status = new TextView(this);
        status.setText("Insira o token do SDK do Muse para abrir o pareamento.");
        page.addView(status);
        token = new EditText(this);
        token.setHint("Token do SDK do Muse");
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setSaveEnabled(false);
        page.addView(token);
        Button start = new Button(this);
        start.setText("Abrir pareamento");
        start.setOnClickListener(view -> open());
        page.addView(start);
        confirm = new Button(this);
        confirm.setText("Confirmar pareamento");
        confirm.setEnabled(false);
        confirm.setOnClickListener(view -> {
            if (core != 0 && LinkCore.confirm(core)) confirm.setEnabled(false);
        });
        page.addView(confirm);
        Button stop = new Button(this);
        stop.setText("Fechar pareamento");
        stop.setOnClickListener(view -> { close(); status.setText("Pareamento fechado."); });
        page.addView(stop);
        setContentView(page);
    }

    /** "MuseGadget-" + last 3 identity bytes, uppercase hex (mgls_format_name). */
    private static String formatName(byte[] id) {
        return String.format(java.util.Locale.US, "MuseGadget-%02X%02X%02X",
                id[3] & 0xff, id[4] & 0xff, id[5] & 0xff);
    }

    private byte[] identity() {
        android.content.SharedPreferences prefs = getSharedPreferences("device", MODE_PRIVATE);
        String saved = prefs.getString("id", null);
        if (saved != null) return android.util.Base64.decode(saved, android.util.Base64.NO_WRAP);
        byte[] value = randomBytes(6);
        value[0] = (byte)((value[0] & 0xfc) | 2);
        if (!prefs.edit().putString("id", android.util.Base64.encodeToString(value,
                android.util.Base64.NO_WRAP)).commit()) throw new IllegalStateException("identity");
        return value;
    }

    private void open() {
        close();
        String value = token.getText().toString().trim();
        if (!value.matches("mgst_[!-~]{1,91}")) {
            status.setText("Insira um token válido do SDK do Muse.");
            return;
        }
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null || !adapter.isEnabled() || (advertiser = adapter.getBluetoothLeAdvertiser()) == null) {
            status.setText("Ligue o Bluetooth para abrir o pareamento.");
            return;
        }
        byte[] secret = value.getBytes(StandardCharsets.US_ASCII);
        try {
            byte[] idBytes = identity();
            deviceName = formatName(idBytes);
            // GAP name the phone lists in Add Device; also sent in scan response.
            try { adapter.setName(deviceName); } catch (RuntimeException ignored) { }
            core = LinkCore.create(this, idBytes, secret);
            if (core == 0) throw new IllegalStateException("pairing core");
            token.setText("");
            server = manager.openGattServer(this, callbacks(generation));
            BluetoothGattService service = new BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
            service.addCharacteristic(new BluetoothGattCharacteristic(RX,
                    BluetoothGattCharacteristic.PROPERTY_WRITE | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
                    BluetoothGattCharacteristic.PERMISSION_WRITE));
            tx = new BluetoothGattCharacteristic(TX,
                    BluetoothGattCharacteristic.PROPERTY_READ | BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                    BluetoothGattCharacteristic.PERMISSION_READ);
            tx.addDescriptor(new BluetoothGattDescriptor(CCCD,
                    BluetoothGattDescriptor.PERMISSION_READ | BluetoothGattDescriptor.PERMISSION_WRITE));
            service.addCharacteristic(tx);
            if (server == null || !server.addService(service)) throw new IllegalStateException("GATT service");
            status.setText("Abrindo serviço Bluetooth…");
            handler.post(tick);
        } catch (RuntimeException | LinkageError error) {
            fail("Não foi possível abrir o serviço Bluetooth do Muse.");
        } finally {
            Arrays.fill(secret, (byte)0);
        }
    }

    private BluetoothGattServerCallback callbacks(int current) {
        return new BluetoothGattServerCallback() {
            private void dispatch(Runnable action) {
                handler.post(() -> { if (current == generation && core != 0) action.run(); });
            }
            @Override public void onServiceAdded(int result, BluetoothGattService service) {
                dispatch(() -> {
                    if (result == BluetoothGatt.GATT_SUCCESS) announce(current);
                    else fail("O Android recusou o serviço Bluetooth do Muse.");
                });
            }
            @Override public void onConnectionStateChange(BluetoothDevice device, int result, int state) {
                dispatch(() -> {
                    if (state == BluetoothProfile.STATE_CONNECTED && result == BluetoothGatt.GATT_SUCCESS) {
                        if (peer != null) { server.cancelConnection(device); return; }
                        peer = device;
                        LinkCore.connected(core, SystemClock.elapsedRealtime());
                    } else if (device.equals(peer)) {
                        LinkCore.disconnected(core);
                        peer = null;
                        subscribed = sending = false;
                        confirm.setEnabled(false);
                    }
                });
            }
            @Override public void onMtuChanged(BluetoothDevice device, int mtu) {
                dispatch(() -> { if (device.equals(peer)) LinkCore.mtu(core, mtu); });
            }
            @Override public void onNotificationSent(BluetoothDevice device, int result) {
                dispatch(() -> { if (device.equals(peer)) sending = false; });
            }
            @Override public void onCharacteristicWriteRequest(BluetoothDevice device, int request,
                    BluetoothGattCharacteristic characteristic, boolean prepared, boolean response, int offset, byte[] raw) {
                byte[] payload = raw.clone();
                dispatch(() -> {
                    boolean accepted = device.equals(peer) && RX.equals(characteristic.getUuid())
                            && !prepared && offset == 0;
                    if (response) server.sendResponse(device, request, accepted ? BluetoothGatt.GATT_SUCCESS
                            : BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, 0, null);
                    if (accepted) LinkCore.receive(core, payload);
                });
            }
            @Override public void onCharacteristicReadRequest(BluetoothDevice device, int request, int offset,
                    BluetoothGattCharacteristic characteristic) {
                dispatch(() -> read(device, request, offset, device.equals(peer) && TX.equals(characteristic.getUuid())
                        ? LinkCore.status(core) : null));
            }
            @Override public void onDescriptorReadRequest(BluetoothDevice device, int request, int offset,
                    BluetoothGattDescriptor descriptor) {
                dispatch(() -> read(device, request, offset, device.equals(peer) && CCCD.equals(descriptor.getUuid())
                        ? (subscribed ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        : BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE) : null));
            }
            @Override public void onDescriptorWriteRequest(BluetoothDevice device, int request,
                    BluetoothGattDescriptor descriptor, boolean prepared, boolean response, int offset, byte[] value) {
                boolean enable = Arrays.equals(value, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                boolean disable = Arrays.equals(value, BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE);
                dispatch(() -> {
                    boolean accepted = device.equals(peer) && CCCD.equals(descriptor.getUuid())
                            && !prepared && offset == 0 && (enable || disable);
                    if (accepted) subscribed = enable;
                    if (response) server.sendResponse(device, request, accepted ? BluetoothGatt.GATT_SUCCESS
                            : BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, 0, null);
                });
            }
        };
    }

    private void read(BluetoothDevice device, int request, int offset, byte[] value) {
        int result = value == null ? BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED
                : offset < 0 || offset > value.length ? BluetoothGatt.GATT_INVALID_OFFSET : BluetoothGatt.GATT_SUCCESS;
        server.sendResponse(device, request, result, offset,
                result == BluetoothGatt.GATT_SUCCESS ? Arrays.copyOfRange(value, offset, value.length) : null);
    }

    // Legacy advertising fits one 128-bit UUID (31 B). The J8's stack drops
    // the combined adv+scan-response, so alternate two short packets every
    // ADV_TURN_MS like the ESP32 reference (ble_server.c ADV_TURN_MS):
    //   A: flags + service UUID + manufacturer FFFF flags (0x02 / 0x03)
    //   B: flags + complete local name MuseGadget-XXXXXX
    // Scanners merge both, so the phone sees name + service + flags together.
    private static final long ADV_TURN_MS = 1500;
    private final Runnable advTurn = new Runnable() {
        @Override public void run() {
            if (advertiser == null || advertisement == null || core == 0) return;
            advNamed = !advNamed;
            restartAdvertising(advNamed);
            handler.postDelayed(this, ADV_TURN_MS);
        }
    };
    private boolean advNamed;
    private AdvertiseCallback advCb;

    private void startAdvPacket(boolean named) {
        AdvertiseSettings settings = new AdvertiseSettings.Builder().setConnectable(true).build();
        AdvertiseData data;
        if (named) {
            data = new AdvertiseData.Builder().setIncludeDeviceName(true).build();
        } else {
            data = new AdvertiseData.Builder().addServiceUuid(new ParcelUuid(SERVICE))
                    .addManufacturerData(0xffff, new byte[]{(byte)(store.exists() ? 3 : 2)}).build();
        }
        advertiser.startAdvertising(settings, data, advCb);
    }

    private void restartAdvertising(boolean named) {
        if (advertiser == null || advertisement == null) return;
        try {
            advertiser.stopAdvertising(advertisement);
        } catch (RuntimeException ignored) { }
        startAdvPacket(named);
    }

    private void announce(int current) {
        advCb = new AdvertiseCallback() {
            @Override public void onStartSuccess(AdvertiseSettings settings) {
                if (current == generation) status.setText("Anunciando como " + deviceName
                        + ". No iPhone, abra Muse → Settings → Devices → Add Device.");
            }
            @Override public void onStartFailure(int result) {
                if (current == generation) fail("Falha ao anunciar o Muse pelo Bluetooth. Código: " + result);
            }
        };
        advertisement = advCb;
        advNamed = false;
        try {
            startAdvPacket(false);
            handler.postDelayed(advTurn, ADV_TURN_MS);
        } catch (RuntimeException error) { fail("Não foi possível iniciar o anúncio Bluetooth."); }
    }

    @Override public int notifyPairing(byte[] data) {
        if (peer == null || !subscribed) return -1;
        if (sending) return 1;
        tx.setValue(data);
        if (!server.notifyCharacteristicChanged(peer, tx, false)) return -1;
        sending = true;
        return 0;
    }
    @Override public void disconnectPairing() { if (peer != null) server.cancelConnection(peer); }
    @Override public byte[] randomBytes(int size) {
        byte[] result = new byte[size]; random.nextBytes(result); return result;
    }
    @Override public boolean savePairing(byte[] access, byte[] refresh, byte[] proof) {
        try { return store.write(access, refresh, proof); }
        finally { Arrays.fill(access, (byte)0); Arrays.fill(refresh, (byte)0); Arrays.fill(proof, (byte)0); }
    }
    @Override public boolean erasePairing() { return store.erase(); }
    @Override public boolean hasPairing() { return store.exists(); }
    @Override public void pairingEvent(int event) {
        confirm.setEnabled(event == 2);
        switch (event) {
            case 2: status.setText("O iPhone solicitou pareamento. Confirme aqui no J8."); break;
            case 3: status.setText("Confirmação aceita. Aguardando cadastro pelo Muse."); break;
            case 6: status.setText("Credenciais recebidas e salvas no J8."); break;
            case 7: status.setText("O J8 não conseguiu salvar as credenciais."); break;
            case 8: status.setText("Pareamento removido."); break;
        }
    }

    private void fail(String message) { close(); status.setText(message); }
    private void close() {
        generation++;
        handler.removeCallbacks(tick);
        handler.removeCallbacks(advTurn);
        if (advertiser != null && advertisement != null) advertiser.stopAdvertising(advertisement);
        if (server != null) server.close();
        if (core != 0) LinkCore.destroy(core);
        core = 0;
        server = null;
        peer = null;
        advertiser = null;
        advertisement = null;
        subscribed = sending = false;
        confirm.setEnabled(false);
    }
    // Screen lock / backgrounding must NOT kill the advertiser mid-pairing.
    // Cleanup only when the activity is actually destroyed; the user-visible
    // stop path is the "Fechar pareamento" button.
    @Override protected void onDestroy() { close(); super.onDestroy(); }
}
