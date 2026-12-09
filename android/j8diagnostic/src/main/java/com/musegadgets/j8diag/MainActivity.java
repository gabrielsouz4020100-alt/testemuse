package com.musegadgets.j8diag;

import android.app.Activity;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.os.Bundle;
import android.os.ParcelUuid;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class MainActivity extends Activity {
    private static final UUID SERVICE = UUID.fromString("51973940-dc39-4c43-989e-9dbf505f7b01");
    private static final UUID READ = UUID.fromString("51973940-dc39-4c43-989e-9dbf505f7b02");
    private TextView status;
    private BluetoothGattServer server;
    private BluetoothLeAdvertiser advertiser;
    private AdvertiseCallback advertisement;
    private int generation;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(32, 40, 32, 32);
        TextView title = new TextView(this);
        title.setText("Diagnóstico Bluetooth do Galaxy J8");
        title.setTextSize(23);
        page.addView(title);
        status = new TextView(this);
        status.setTextSize(17);
        status.setText("Ative o Bluetooth e toque em Iniciar teste.");
        page.addView(status);
        Button start = new Button(this);
        start.setText("Iniciar teste");
        start.setOnClickListener(view -> startProbe());
        page.addView(start);
        Button stop = new Button(this);
        stop.setText("Parar");
        stop.setOnClickListener(view -> {
            closeProbe();
            status.setText("Teste parado.");
        });
        page.addView(stop);
        setContentView(page);
    }

    private void startProbe() {
        closeProbe();
        int current = generation;
        BluetoothManager manager = getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager == null ? null : manager.getAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            status.setText("Ligue o Bluetooth e tente novamente.");
            return;
        }
        advertiser = adapter.getBluetoothLeAdvertiser();
        if (advertiser == null || !adapter.isMultipleAdvertisementSupported()) {
            status.setText("O Android deste aparelho não oferece anúncios Bluetooth LE.");
            return;
        }
        status.setText("Registrando serviço de teste…");
        try {
            server = manager.openGattServer(this, callback(current));
            BluetoothGattService service = new BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
            service.addCharacteristic(new BluetoothGattCharacteristic(READ,
                    BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ));
            if (server == null || !server.addService(service)) {
                fail("Não foi possível registrar o serviço Bluetooth.");
            }
        } catch (RuntimeException error) {
            fail("Erro ao abrir o Bluetooth: " + error.getClass().getSimpleName());
        }
    }

    private BluetoothGattServerCallback callback(int current) {
        return new BluetoothGattServerCallback() {
            @Override public void onServiceAdded(int result, BluetoothGattService service) {
                runOnUiThread(() -> {
                    if (current != generation) return;
                    if (result == BluetoothGatt.GATT_SUCCESS) startAdvertising(current);
                    else fail("O Android recusou o serviço Bluetooth. Código: " + result);
                });
            }

            @Override public void onConnectionStateChange(BluetoothDevice device, int result, int state) {
                if (result == BluetoothGatt.GATT_SUCCESS && state == BluetoothProfile.STATE_CONNECTED) {
                    runOnUiThread(() -> {
                        if (current == generation) status.setText("Outro aparelho conectou ao serviço de teste.");
                    });
                }
            }

            @Override public void onCharacteristicReadRequest(BluetoothDevice device, int request,
                    int offset, BluetoothGattCharacteristic characteristic) {
                runOnUiThread(() -> {
                    if (current != generation || server == null) return;
                    byte[] value = "Muse J8 BLE OK".getBytes(StandardCharsets.UTF_8);
                    if (!READ.equals(characteristic.getUuid())) {
                        server.sendResponse(device, request, BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED, offset, null);
                    } else if (offset > value.length || offset < 0) {
                        server.sendResponse(device, request, BluetoothGatt.GATT_INVALID_OFFSET, offset, null);
                    } else if (server.sendResponse(device, request, BluetoothGatt.GATT_SUCCESS, offset,
                            java.util.Arrays.copyOfRange(value, offset, value.length))) {
                        status.setText("Teste concluído: outro aparelho leu o serviço Bluetooth.");
                    }
                });
            }
        };
    }

    private void startAdvertising(int current) {
        advertisement = new AdvertiseCallback() {
            @Override public void onStartSuccess(AdvertiseSettings settings) {
                if (current == generation) {
                    status.setText("Anúncio Bluetooth ativo. Deixe esta tela aberta.\nIdentificador do serviço: " + SERVICE);
                }
            }
            @Override public void onStartFailure(int result) {
                if (current == generation) fail("O Android recusou o anúncio Bluetooth. Código: " + result);
            }
        };
        try {
            advertiser.startAdvertising(new AdvertiseSettings.Builder().setConnectable(true).build(),
                    new AdvertiseData.Builder().addServiceUuid(new ParcelUuid(SERVICE)).build(), advertisement);
        } catch (RuntimeException error) {
            fail("Erro ao anunciar: " + error.getClass().getSimpleName());
        }
    }

    private void fail(String message) {
        closeProbe();
        status.setText(message);
    }

    private void closeProbe() {
        generation++;
        if (advertiser != null && advertisement != null) advertiser.stopAdvertising(advertisement);
        if (server != null) server.close();
        advertisement = null;
        advertiser = null;
        server = null;
    }

    @Override protected void onStop() {
        closeProbe();
        status.setText("Teste parado. Toque em Iniciar teste para repetir.");
        super.onStop();
    }
}
