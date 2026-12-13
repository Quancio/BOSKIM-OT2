# BOSKI MŁOT – plugin do Minecrafta (Paper 26.2+, Java 25)

Customowy młot w stylu Mjolnira: efekty pasywne, pioruny, lot, rzut z powrotem do ręki i zdolność **Gniew Burzy**.

## Struktura projektu

```
BoskiMlot/
├─ pom.xml
├─ .github/workflows/build.yml          ← darmowa kompilacja na GitHub Actions
├─ src/main/java/pl/boskimlot/
│  ├─ BoskiMlotPlugin.java              ← główna klasa, komenda /boskimlot
│  ├─ HammerItem.java                   ← tworzenie i rozpoznawanie przedmiotu (PDC)
│  ├─ HammerManager.java                ← cała logika: pasywki, rzut, lot, burza, sprzątanie
│  ├─ ThrownHammer.java                 ← rzucony młot (ItemDisplay) i jego powrót
│  ├─ HammerListener.java               ← zdarzenia (kliknięcia, uderzenia, upadek, śmierć...)
│  ├─ Fx.java                           ← cząsteczki i dźwięki
│  └─ Settings.java                     ← wartości z config.yml
├─ src/main/resources/{plugin.yml, config.yml}
└─ resourcepack/                        ← Resource Pack (osobny ZIP)
   ├─ pack.mcmeta
   └─ assets/
      ├─ minecraft/items/netherite_axe.json            ← custom_model_data 1001 → model młota
      └─ boskimlot/
         ├─ models/item/boski_mlot.json                ← model domyślny (2D)
         ├─ models/item/boski_mlot_3d.json             ← przykładowy model 3D
         └─ textures/item/boski_mlot.png               ← tekstura zastępcza 16x16
```

## Kompilacja za darmo (GitHub Actions)

1. Załóż repozytorium na GitHubie i wrzuć do niego **całą zawartość** tego folderu (razem z ukrytym `.github`).
2. Wejdź w zakładkę **Actions** – workflow „Build BoskiMlot" uruchomi się sam po każdym pushu (lub kliknij *Run workflow*).
3. Po ok. 1–2 minutach otwórz zakończony przebieg i w sekcji **Artifacts** pobierz:
   - `BoskiMlot-plugin` → plik `BoskiMlot-1.0.0.jar`,
   - `BoskiMlot-ResourcePack` → `BoskiMlot-ResourcePack.zip` + `.sha1`.
4. (Opcjonalnie) Wypchnij tag, np. `git tag v1.0.0 && git push --tags` – pliki trafią do **Releases** (trwały link do paczki).

Lokalnie: `mvn clean package` (JDK 25) → `target/BoskiMlot-1.0.0.jar`.

## Instalacja

1. Wrzuć `.jar` do folderu `plugins/` serwera Paper **26.2 lub nowszego** i zrestartuj serwer.
2. Wpisz `/boskimlot` – dostajesz młot (wymaga uprawnienia `boskimlot.give`, domyślnie OP).

### Resource Pack (żeby młot wyglądał jak młot)

W `server.properties`:

```
resource-pack=https://TWOJ_LINK/BoskiMlot-ResourcePack.zip
resource-pack-sha1=<zawartość pliku BoskiMlot-ResourcePack.sha1, tylko skrót>
require-resource-pack=true
```

Link musi prowadzić bezpośrednio do pliku ZIP (np. asset z GitHub Releases). Bez paczki gracze zobaczą zwykłą, świecącą siekierę z netheritu – mechaniki działają tak samo.

## Komendy i uprawnienia

| Komenda | Opis | Uprawnienie |
|---|---|---|
| `/boskimlot` (alias `/mlot`) | daje młot sobie | `boskimlot.give` (op) |
| `/boskimlot <gracz>` | daje młot graczowi | `boskimlot.give.others` (op) |
| `/boskimlot reload` | przeładowuje `config.yml` | `boskimlot.reload` (op) |
| – | używanie zdolności i pasywek | `boskimlot.use` (domyślnie wszyscy) |

## Sterowanie

| Akcja | Efekt |
|---|---|
| Trzymanie w dowolnej ręce | Szybkość II, Siła II, Odporność I, Odporność na ogień, brak obrażeń od upadku |
| Uderzenie | Wysokie obrażenia, wizualny piorun, niebieskie cząsteczki, okrąg, grzmot, mocny odrzut |
| **Shift + PPM** | **Lot Burzy** – lot w kierunku patrzenia z wyciągnięciem w górę, ślad cząsteczek |
| **PPM** | **Rzut** – latający młot razi wszystko po drodze, wraca do ręki po zasięgu / uderzeniu w blok |
| **Shift + LPM** (powietrze lub blok) | **Gniew Burzy** – rozchodzący się pierścień i łańcuch błyskawic na wrogów w promieniu 7 kratek |

Gniew Burzy i rzut **nigdy nie ranią właściciela**, oswojonych zwierząt, graczy w kreatywnym/spektatorze, graczy z tej samej drużyny (bez friendly-fire) ani NPC (metadata `NPC`). Burza domyślnie bije tylko wrogie moby i graczy (PvP musi być włączone w świecie).

## Bezpieczeństwo przedmiotu i sprzątanie

- Młot rozpoznaje się po sekretnym kluczu w `PersistentDataContainer` – zmiana nazwy w kowadle go nie podrobi.
- Rzucony młot jest zabierany z ręki i trzymany w pamięci pluginu **oraz** w danych gracza (kopia zapasowa). Przy powrocie wraca na swój slot, a gdy zajęty – do ekwipunku, a gdy pełny – leży pod nogami (tylko dla właściciela, bez znikania).
- Wyjście z serwera, śmierć (wypada z lupem lub wraca przy keepInventory), wyłączenie pluginu, przeładowanie, unload chunka, zmiana świata, crash serwera – w każdym z tych przypadków młot wraca do gracza.
- `ItemDisplay` jest nietrwały (`setPersistent(false)`), więc nigdy nie zapisuje się na dysk. Cała logika działa na **jednym** zadaniu co tick – brak wiszących tasków per gracz.

## Podmiana wyglądu młota

**Tekstura 2D (najprościej):** podmień `resourcepack/assets/boskimlot/textures/item/boski_mlot.png` własną grafiką 16x16 lub 32x32 (młot skierowany głowicą w prawy górny róg, jak narzędzia).

**Model 3D z Blockbencha (Mjolnir z Avengersów):**
1. Blockbench → *File → New → Java Block/Item*, zbuduj lub zaimportuj model, pomaluj teksturę.
2. Zapisz model jako `resourcepack/assets/boskimlot/models/item/boski_mlot.json`, a teksturę (PNG) w `.../textures/item/`. Ścieżki tekstur w modelu muszą mieć postać `boskimlot:item/nazwa`.
3. W Blockbenchu ustaw w zakładce *Display* pozycje dla ręki (first/third person), `gui`, `ground` i `fixed` (`fixed` odpowiada za wygląd **rzuconego** młota).
4. Spakuj ponownie paczkę (Actions robi to sam po pushu) i zaktualizuj `resource-pack-sha1` na serwerze – skrót się zmienia przy każdej zmianie ZIP-a.

Plik `boski_mlot_3d.json` to wyłącznie przykład struktury; aby go użyć, zmień w `assets/minecraft/items/netherite_axe.json` ścieżkę modelu na `boskimlot:item/boski_mlot_3d`.

## Konfiguracja

Wszystkie liczby (obrażenia, zasięg, cooldowny, promień burzy, PvP) są w `plugins/BoskiMlot/config.yml`. Sekcja `item.*` wpisuje się w przedmiot przy tworzeniu – po zmianie dla sobie nowy młot.

## Uwagi

- Cel: Paper **26.2+**, Java 25 (kod pisany pod API 1.21.4 – jeśli build zgłosi zmienione nazwy w API, popraw wskazane linie). Folia nie jest wspierana.
- Lot ustawia prędkość gracza co tick. Jeśli serwer wyrzuca graczy za „Flying is not enabled", ustaw `allow-flight=true` w `server.properties` lub zmniejsz `flight.duration-ticks`. Anty-cheaty mogą wymagać wyjątku dla lotu.
- Pioruny to `strikeLightningEffect` – czysto wizualne (bez ognia, bez ładowania creeperów), a obrażenia zadaje sam plugin.
