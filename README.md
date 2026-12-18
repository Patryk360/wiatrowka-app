# Wiatrówka

Aplikacja Android Patryka do strzelectwa wiatrówkowego: mapa miejsc i stref ryzyka, tarcza elektroniczna na ESP32 przez BLE oraz dziennik sesji. Interfejs po polsku, dane tylko lokalnie na telefonie, bez konta i bez chmury.

Wersja 0.2.0.

## Aktualizacje

Aplikacja sprawdza najnowszy GitHub Release tego repozytorium. Gdy dostępna jest nowsza wersja, pokazuje baner i po dotknięciu przycisku pobiera APK z release'a oraz otwiera instalator. Każda wersja jest publikowana jako release z plikiem APK, a poprzedni release jest usuwany.

## Funkcje

### Mapa miejsc i stref ryzyka

- Mapa OpenStreetMap przez osmdroid, bez klucza API. Domyślnie pokazuje okolice Stargardu.
- Przycisk „Pobierz strefy ryzyka” pobiera z Overpass API obiekty dla widocznego obszaru mapy i rysuje je jako nakładki:
  - czerwone: budynki, szkoły i przedszkola, place zabaw, cmentarze, szpitale, tereny wojskowe i obszary chronione,
  - pomarańczowe: drogi,
  - żółte: parki, boiska, tereny zabudowy i ścieżki.
- Własne miejsca: długie przytrzymanie mapy albo przycisk „Dodaj miejsce tutaj”. Każde miejsce ma nazwę, status (sprawdzone / niepewne / nie strzelać), notatki, dystans do tarczy, kierunek strzału, zasięg i szerokość sektora.
- Dla wybranego miejsca aplikacja rysuje sektor strzału i pokazuje odległość do najbliższego pobranego obiektu ryzyka.
- Mapa ocenia ryzyko i nie jest pozwoleniem na strzelanie. Brak czerwonej strefy nie oznacza, że wolno strzelać.

### Tarcza elektroniczna

- Skanowanie BLE urządzenia `WiatrowkaTarget`, połączenie i odbiór powiadomień o trafieniach w formacie `HIT;numer;szczyt;czas_ms`.
- Sesja na żywo: licznik trafień, ręczne pudła, skuteczność, czas serii, start/stop/reset.
- Symulator trafień do testów bez sprzętu.
- Zapis serii w dzienniku.
- Firmware ESP32 w katalogu `firmware/`: MicroPython, piezo na ADC, kalibracja progu po szumie tła, blokada 250 ms po trafieniu, wysyłka zdarzenia przez BLE.

### Dziennik sesji

- Lista sesji: data, miejsce z mapy albo wpisane ręcznie, dystans, wiatrówka, śrut, pogoda, wiatr, notatki, trafienia i pudła.
- Statystyki: liczba sesji, trafienia, pudła, skuteczność i średnia trafień na sesję.
- Dane zapisywane lokalnie w pliku JSON w pamięci aplikacji. Wybrałem JSON zamiast Room, bo w wersji 0.1.0 są tylko dwie listy obiektów, a JSON nie wymaga KSP ani migracji bazy. Jeśli dziennik urośnie o zdjęcia, wykresy i wyszukiwanie, warto przejść na Room.

## Bezpieczeństwo i prawo

- Wiatrówka o energii do 17 J nie wymaga pozwolenia. Powyżej 17 J to broń pneumatyczna i obowiązują inne zasady, m.in. rejestracja oraz strzelnica do celów sportowych i szkoleniowych.
- W Polsce nie ma oficjalnej mapy miejsc, w których wolno strzelać z wiatrówki, analogicznej do DroneTower dla dronów. Ta aplikacja nie wydaje pozwolenia i nie zastępuje przepisów, lokalnych zakazów ani zgody właściciela terenu.
- Nie strzelaj w miejscach publicznych w sposób zagrażający ludziom, zwierzętom i mieniu. Zawsze miej bezpieczne tło i kulochwyt, który zatrzyma śrut także przy pudle i rykoszecie.
- Dane OpenStreetMap mogą być niepełne albo nieaktualne. Brak budynku, ścieżki albo zakazu na mapie nie oznacza, że ich nie ma w terenie.
- Piezo podłączaj tylko przez układ zabezpieczający opisany w `firmware/README.md`. Bezpośrednie podłączenie do GPIO może uszkodzić ESP32.

## Budowanie

Wymagania: JDK 17 i Android SDK z platformą 36. Projekt używa Gradle 8.13, AGP 8.13.2, Kotlina 2.2.21 i Jetpack Compose.

```bash
gradle :app:testDebugUnitTest :app:assembleDebug
```

APK debug powstaje w `app/build/outputs/apk/debug/app-debug.apk`.

W repozytorium nie ma pliku `gradlew` ani `gradle-wrapper.jar`, tak samo jak w pm-schedule-android. CI instaluje Gradle 8.13 przez `gradle/actions/setup-gradle`. Lokalnie użyj zainstalowanego Gradle 8.13 albo wygeneruj wrapper poleceniem `gradle wrapper --gradle-version 8.13`.

Workflow CI jest w `.github/workflows/android.yml`: buduje APK debug, uruchamia testy jednostkowe i wgrywa APK jako artefakt `wiatrowka-debug-apk`.

## Struktura

- `app/src/main/java/pl/patrykp/wiatrowka/map/` — mapa osmdroid i klient Overpass API,
- `app/src/main/java/pl/patrykp/wiatrowka/target/` — ekran tarczy i klient BLE,
- `app/src/main/java/pl/patrykp/wiatrowka/journal/` — dziennik sesji,
- `app/src/main/java/pl/patrykp/wiatrowka/data/` — modele, zapis JSON i obliczenia geograficzne,
- `firmware/` — MicroPython dla ESP32-C3/S3 i opis podłączenia piezo.

## Plan rozwoju

1. Test etapu 0 z planu MVP: co najmniej 50 trafień bez pominięć i fałszywych wykryć w dwóch sesjach, strojenie progu i mocowania piezo.
2. Zdjęcia tarczy i miejsca w dzienniku, wykres skuteczności w czasie.
3. Pobieranie stref ryzyka automatycznie po przesunięciu mapy, z cache, żeby nie obciążać Overpass API.
4. Sprawdzenie, czy sektor strzału przecina pobrane obiekty ryzyka, zamiast samej odległości do najbliższego obiektu.
5. Wykrywanie sektora trafienia kilkoma czujnikami piezo, dopiero potem dokładny punkt trafienia kamerą albo różnicami czasu.
6. Eksport i import danych JSON, kopia zapasowa miejsc i sesji.

## Uwagi techniczne

- osmdroid 6.1.20 jest ostatnią wersją tej biblioteki i projekt jest zarchiwizowany, ale działa bez klucza API i bez usług Google. Jeśli mapa zacznie sprawiać problemy na nowszym Androidzie, kandydatem do podmiany jest MapLibre.
- Overpass API jest darmowe i ma limity. Aplikacja pobiera strefy tylko na żądanie i tylko dla mniejszego obszaru mapy.
