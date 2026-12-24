# Firmware tarczy elektronicznej

Kod MicroPython dla ESP32-C3-Zero i ESP32-S3-Pico. Urządzenie ogłasza się przez BLE jako `WiatrowkaTarget` i wysyła powiadomienia w formacie `HIT;numer;szczyt;czas_ms`.

## Podłączenie piezo

Nie podłączaj dysku piezo bezpośrednio do GPIO. Przy mocnym uderzeniu piezo potrafi dać impuls rzędu dziesiątek woltów i uszkodzić ESP32.

Układ wejściowy:

- jeden przewód piezo do GND,
- drugi przewód piezo do węzła wejściowego,
- rezystor 1 MΩ między węzłem wejściowym a GND,
- rezystor szeregowy 1–10 kΩ z węzła wejściowego do pinu ADC,
- ograniczenie napięcia na pinie ADC do ok. 3,3 V: dioda Zenera 3,3 V do GND albo dwie diody Schottky'ego do GND i 3V3,
- piezo przyklejone z tyłu metalowej tarczy albo kulochwytu, tak aby nie było bezpośrednio na linii śrutu.

Domyślny pin w `main.py` to GPIO4. Na ESP32-C3-Zero GPIO4 jest wejściem ADC1. Na ESP32-S3-Pico też możesz użyć GPIO4 albo zmienić `PIEZO_PIN` na inny pin ADC1 dostępny na płytce.

## Uruchomienie

1. Wgraj MicroPython na ESP32.
2. Skopiuj `main.py` na płytkę, np. przez Thonny.
3. Zasil płytkę z powerbanka USB.
4. Po starcie firmware przez chwilę mierzy szum tła i ustawia próg wykrywania. W tym czasie nie uderzaj w tarczę.
5. W aplikacji Android otwórz zakładkę „Tarcza” i kliknij „Szukaj tarczy”.

## Strojenie

- `MIN_THRESHOLD` podnieś, jeśli tarcza łapie fałszywe trafienia od wiatru, chodzenia albo dotykania stojaka.
- `MIN_THRESHOLD` obniż, jeśli słabe trafienia w krawędź są pomijane.
- `LOCKOUT_MS` ustaw w zakresie 150–300 ms. Za krótka blokada liczy drgania tarczy jako kilka strzałów, za długa może zgubić szybkie kolejne trafienie.
- Najpierw zrób test z planu MVP: co najmniej 50 trafień, brak pominięć i brak fałszywych wykryć w dwóch osobnych sesjach.

## BLE

- Nazwa urządzenia: `WiatrowkaTarget`
- Usługa: `7f3a0001-6d2e-4b1a-9c0d-1a2b3c4d5e6f`
- Charakterystyka trafień: `7f3a0002-6d2e-4b1a-9c0d-1a2b3c4d5e6f`
- Format powiadomienia: `HIT;numer;szczyt;czas_ms`, np. `HIT;12;1840;53210`

## Test połączenia

Trzy sposoby wywołania testowego trafienia bez strzelania (szczyt 0):

1. W aplikacji: zakładka „Tarcza” albo sesja na żywo, po połączeniu przycisk „Test (1)”.
2. Z dowolnego klienta BLE (np. nRF Connect): zapisz `1` do charakterystyki trafień.
3. W Thonny: przy uruchomionym `main.py` wpisz `1` w konsoli (Shell) i naciśnij Enter.
