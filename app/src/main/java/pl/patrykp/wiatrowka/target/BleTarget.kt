package pl.patrykp.wiatrowka.target

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import java.util.UUID
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class HitEvent(
    val sequence: Int,
    val peak: Int,
    val deviceMillis: Long,
    val receivedAtMillis: Long = System.currentTimeMillis(),
)

enum class BleState {
    IDLE,
    SCANNING,
    CONNECTING,
    CONNECTED,
    ERROR,
}

class BleTarget(context: Context) {

    private val appContext = context.applicationContext
    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter
    private var gatt: BluetoothGatt? = null
    private var hitCharacteristic: BluetoothGattCharacteristic? = null
    private var scanning = false
    private val stateFlow = MutableStateFlow(BleState.IDLE)
    private val messageFlow = MutableStateFlow("Tarcza nie jest połączona.")
    private val hitFlow = MutableSharedFlow<HitEvent>(extraBufferCapacity = 64)

    val state: StateFlow<BleState> = stateFlow.asStateFlow()
    val message: StateFlow<String> = messageFlow.asStateFlow()
    val hits: SharedFlow<HitEvent> = hitFlow.asSharedFlow()

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            val name = result.scanRecord?.deviceName ?: device.name
            if (name == DEVICE_NAME) {
                stopScan()
                connect(device)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            scanning = false
            stateFlow.value = BleState.ERROR
            messageFlow.value = "Skanowanie BLE nie powiodło się, kod $errorCode."
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(
            bluetoothGatt: BluetoothGatt,
            status: Int,
            newState: Int,
        ) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                stateFlow.value = BleState.CONNECTING
                messageFlow.value = "Połączono z tarczą, odkrywam usługi..."
                bluetoothGatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                stateFlow.value = BleState.IDLE
                messageFlow.value = "Tarcza rozłączona."
                bluetoothGatt.close()
                if (gatt === bluetoothGatt) {
                    gatt = null
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(bluetoothGatt: BluetoothGatt, status: Int) {
            val service = bluetoothGatt.getService(SERVICE_UUID)
            val characteristic = service?.getCharacteristic(HIT_CHARACTERISTIC_UUID)
            if (characteristic == null) {
                stateFlow.value = BleState.ERROR
                messageFlow.value = "Nie znaleziono charakterystyki trafień w tarczy."
                return
            }
            hitCharacteristic = characteristic
            bluetoothGatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(CLIENT_CONFIG_UUID)
            if (descriptor != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    bluetoothGatt.writeDescriptor(
                        descriptor,
                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    bluetoothGatt.writeDescriptor(descriptor)
                }
            }
            stateFlow.value = BleState.CONNECTED
            messageFlow.value = "Tarcza połączona. Czekam na trafienia."
        }

        override fun onCharacteristicChanged(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleValue(value)
        }

        @Deprecated("Deprecated in Android 13")
        override fun onCharacteristicChanged(
            bluetoothGatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            @Suppress("DEPRECATION")
            handleValue(characteristic.value ?: ByteArray(0))
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val currentAdapter = adapter
        if (currentAdapter == null || !currentAdapter.isEnabled) {
            stateFlow.value = BleState.ERROR
            messageFlow.value = "Bluetooth jest wyłączony albo niedostępny."
            return
        }
        val scanner = currentAdapter.bluetoothLeScanner
        if (scanner == null) {
            stateFlow.value = BleState.ERROR
            messageFlow.value = "Skaner BLE jest niedostępny."
            return
        }
        disconnect()
        val filter = ScanFilter.Builder()
            .setDeviceName(DEVICE_NAME)
            .setServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanning = true
        stateFlow.value = BleState.SCANNING
        messageFlow.value = "Szukam urządzenia $DEVICE_NAME..."
        scanner.startScan(listOf(filter), settings, scanCallback)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (scanning) {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            scanning = false
        }
        if (stateFlow.value == BleState.SCANNING) {
            stateFlow.value = BleState.IDLE
            messageFlow.value = "Skanowanie zatrzymane."
        }
    }

    @SuppressLint("MissingPermission")
    fun sendTestHit() {
        val currentGatt = gatt
        val characteristic = hitCharacteristic
        if (currentGatt == null || characteristic == null) {
            messageFlow.value = "Tarcza nie jest połączona."
            return
        }
        val payload = byteArrayOf('1'.code.toByte())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            currentGatt.writeCharacteristic(
                characteristic,
                payload,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
            )
        } else {
            @Suppress("DEPRECATION")
            characteristic.value = payload
            @Suppress("DEPRECATION")
            currentGatt.writeCharacteristic(characteristic)
        }
        messageFlow.value = "Wysłano komendę testową 1."
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        stopScan()
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        hitCharacteristic = null
        if (stateFlow.value != BleState.ERROR) {
            stateFlow.value = BleState.IDLE
            messageFlow.value = "Tarcza nie jest połączona."
        }
    }

    @SuppressLint("MissingPermission")
    private fun connect(device: BluetoothDevice) {
        stateFlow.value = BleState.CONNECTING
        messageFlow.value = "Łączę z tarczą..."
        gatt = device.connectGatt(appContext, false, gattCallback)
    }

    private fun handleValue(value: ByteArray) {
        val text = value.toString(Charsets.UTF_8).trim()
        val event = parseHitEvent(text) ?: return
        hitFlow.tryEmit(event)
    }

    companion object {
        const val DEVICE_NAME = "WiatrowkaTarget"
        val SERVICE_UUID: UUID = UUID.fromString("7f3a0001-6d2e-4b1a-9c0d-1a2b3c4d5e6f")
        val HIT_CHARACTERISTIC_UUID: UUID =
            UUID.fromString("7f3a0002-6d2e-4b1a-9c0d-1a2b3c4d5e6f")
        val CLIENT_CONFIG_UUID: UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        fun parseHitEvent(text: String): HitEvent? {
            val parts = text.split(";")
            if (parts.size < 4 || parts[0] != "HIT") {
                return null
            }
            val sequence = parts[1].toIntOrNull() ?: return null
            val peak = parts[2].toIntOrNull() ?: return null
            val deviceMillis = parts[3].toLongOrNull() ?: return null
            return HitEvent(
                sequence = sequence,
                peak = peak,
                deviceMillis = deviceMillis,
            )
        }
    }
}
