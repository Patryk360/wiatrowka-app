import bluetooth
import select
import struct
import sys
import time
from machine import ADC, Pin

DEVICE_NAME = "WiatrowkaTarget"
SERVICE_UUID = bluetooth.UUID("7f3a0001-6d2e-4b1a-9c0d-1a2b3c4d5e6f")
HIT_UUID = bluetooth.UUID("7f3a0002-6d2e-4b1a-9c0d-1a2b3c4d5e6f")
PIEZO_PIN = 4
LOCKOUT_MS = 250
MIN_THRESHOLD = 450
CALIBRATION_SAMPLES = 2000
FLAG_READ = 0x0002
FLAG_WRITE = 0x0008
FLAG_NOTIFY = 0x0010


class TargetBle:
    def __init__(self):
        self.ble = bluetooth.BLE()
        self.ble.active(True)
        self.ble.irq(self.on_irq)
        service = (
            SERVICE_UUID,
            (
                (
                    HIT_UUID,
                    FLAG_READ | FLAG_WRITE | FLAG_NOTIFY,
                ),
            ),
        )
        ((self.hit_handle,),) = self.ble.gatts_register_services((service,))
        self.connections = set()
        self.test_requested = False
        self.advertise()

    def advertise(self):
        name_bytes = DEVICE_NAME.encode()
        uuid_bytes = bytes(SERVICE_UUID)
        payload = bytearray()
        payload += struct.pack("BB", 2, 0x01) + b"\x06"
        payload += struct.pack("BB", len(name_bytes) + 1, 0x09) + name_bytes
        response = bytearray()
        response += struct.pack("BB", len(uuid_bytes) + 1, 0x07) + uuid_bytes
        self.ble.gap_advertise(
            100000,
            adv_data=bytes(payload),
            resp_data=bytes(response),
        )

    def on_irq(self, event, data):
        if event == 1:
            connection_handle, _, _ = data
            self.connections.add(connection_handle)
        elif event == 2:
            connection_handle, _, _ = data
            self.connections.discard(connection_handle)
            self.advertise()
        elif event == 3:
            _, value_handle = data
            if value_handle == self.hit_handle:
                value = self.ble.gatts_read(self.hit_handle).strip()
                if value in (b"1", b"TEST", b"test"):
                    self.test_requested = True

    def send_hit(self, sequence, peak, elapsed_ms):
        message = "HIT;{};{};{}".format(sequence, peak, elapsed_ms).encode()
        self.ble.gatts_write(self.hit_handle, message)
        for connection_handle in list(self.connections):
            try:
                self.ble.gatts_notify(connection_handle, self.hit_handle, message)
            except OSError:
                self.connections.discard(connection_handle)


def calibrate_threshold(adc):
    peak = 0
    total = 0
    for _ in range(CALIBRATION_SAMPLES):
        value = adc.read()
        total += value
        if value > peak:
            peak = value
    average = total // CALIBRATION_SAMPLES
    return max(MIN_THRESHOLD, average + (peak - average) * 3 + 150)


def main():
    adc = ADC(Pin(PIEZO_PIN))
    adc.atten(ADC.ATTN_11DB)
    try:
        adc.width(ADC.WIDTH_12BIT)
    except Exception:
        pass
    threshold = calibrate_threshold(adc)
    print("threshold", threshold)
    ble = TargetBle()
    stdin_poll = select.poll()
    stdin_poll.register(sys.stdin, select.POLLIN)
    sequence = 0
    started_at = time.ticks_ms()
    lockout_until = 0
    while True:
        test_hit = ble.test_requested
        ble.test_requested = False
        if stdin_poll.poll(0):
            if sys.stdin.read(1) == "1":
                test_hit = True
        if test_hit:
            sequence += 1
            elapsed_ms = time.ticks_diff(time.ticks_ms(), started_at)
            print("TEST HIT", sequence, elapsed_ms)
            ble.send_hit(sequence, 0, elapsed_ms)
            lockout_until = time.ticks_add(time.ticks_ms(), LOCKOUT_MS)
        value = adc.read()
        now = time.ticks_ms()
        if value >= threshold and time.ticks_diff(now, lockout_until) >= 0:
            peak = value
            peak_deadline = time.ticks_add(now, 12)
            while time.ticks_diff(time.ticks_ms(), peak_deadline) < 0:
                sample = adc.read()
                if sample > peak:
                    peak = sample
            sequence += 1
            elapsed_ms = time.ticks_diff(now, started_at)
            print("HIT", sequence, peak, elapsed_ms)
            ble.send_hit(sequence, peak, elapsed_ms)
            lockout_until = time.ticks_add(time.ticks_ms(), LOCKOUT_MS)


main()
