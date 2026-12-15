# Follow The Clock

Follow The Clock（原名 ATOSWorldTime）是伺服器端模組，讓 Minecraft 主世界的日夜跟隨現實時間：一個現實日對應一個 Minecraft 日。
時間來源可選 NTP 伺服器（預設 Apple 的 `time.apple.com`）、伺服器本機時鐘或時鐘 API（支援 ATOS 時鐘 API），並可設定時區。

- 版本：`0.6.0`
- 支援：1.7.10 Forge、1.20.1 Forge／NeoForge／Fabric（1.20.1 需 Architectury API）
- 只需裝在伺服器

第一次使用請看[快速上手](docs/QUICKSTART.zh-TW.md)；完整安裝、設定與故障排除請見[功能與使用說明書](docs/USAGE.zh-TW.md)。

## 功能摘要

- 將現實的 24 小時一日映射至 Minecraft 的 24000 個世界時間刻度（現實 06:00 = Minecraft 0）。
- 時間來源：NTP 伺服器、伺服器本機時鐘或時鐘 API（網址需自行填入，格式見[說明書](docs/USAGE.zh-TW.md#時鐘-api-格式)，ATOS 時鐘 API 可直接使用）；時區可設定，例如 `Asia/Taipei`、`Asia/Tokyo`、`UTC+8`。
- 設定可直接改設定檔再 `/ftc reload`，或在聊天室用指令改（會寫回設定檔）。
- 管理員用原版 `/time set …`、`/time add …` 調整時間時，自動暫停跟隨並停在指定的時間；
  之後以 `/ftc on` 恢復。
- 小誤差忽略、中等誤差平滑修正、大誤差直接校正；世界時間只往前走，不倒退。
- 開啟跟隨時保存並停用 `doDaylightCycle`，關閉時恢復原狀。
- 網路查詢在低優先權背景執行緒執行，不阻塞伺服器 tick；NTP 預設每 15 分鐘才查一次，
  其間以測得的時差修正本機時鐘。
- 使用獨立、非阻塞、會輪替的 `logs/ATOSWorldTime.log`。
- Dynmap 為選配；跟隨開啟時暫停其 Full/Radius 與 Update 渲染，關閉時恢復。

## 指令

    /ftc status
    /ftc on
    /ftc off
    /ftc sync
    /ftc source ntp [伺服器]
    /ftc source system
    /ftc source api [網址]
    /ftc timezone <時區|default>
    /ftc interval <5..3600>
    /ftc reload

`/ftc` 是 `/followtheclock` 的簡寫，兩者相同。所有指令需要權限等級 2。
`source` 後面可以直接接伺服器或網址，切換來源時一併設定；省略時沿用上次存的。

## 安裝

1. 備份世界並關閉伺服器。
2. 從 GitHub Releases 下載對應版本的 JAR：
   - 1.7.10：`FollowTheClock-1.7.10-0.6.0.jar`
   - 1.20.1 Forge／NeoForge：`FollowTheClock-1.20.1-forge-0.6.0.jar`
   - 1.20.1 Fabric：`FollowTheClock-1.20.1-fabric-0.6.0.jar`
3. 將 JAR 放入伺服器的 `mods` 資料夾，並移除舊版（包含舊名 `ATOSWorldTime-*.jar`）。
4. 啟動後執行 `/ftc status`，確認時區與時間來源，再以 `/ftc on` 開啟。

## 專案結構與建置

| 資料夾 | 內容 |
|---|---|
| `common/` | 與 Minecraft 版本無關的共用程式：時間來源、校時、指令、Dynmap 控制與測試 |
| `mc1.7.10/` | Forge 1.7.10 版（ForgeGradle 1.2） |
| `mc1.20.1/` | 1.20.1 版（Architectury：`common`、`fabric`、`forge`） |

1.7.10 版需要 JDK 8：

```text
cd mc1.7.10
gradlew.bat clean build
```

成品位於 `mc1.7.10/build/libs/`，共用程式的測試也在這個建置中執行。發布前必須確認 `reobf` 是最後一個產生成品的步驟。

1.20.1 版需要以 Java 17 執行 Gradle（沒有 JDK 17 時會自動下載編譯用的 JDK）：

```text
cd mc1.20.1
gradlew.bat build
```

成品位於 `mc1.20.1/fabric/build/libs/` 與 `mc1.20.1/forge/build/libs/`（沒有 `-dev` 字尾的那個）。

## 運作與相容性

開啟跟隨時會保存目前的 `doDaylightCycle`，再把它設為 `false`；關閉跟隨時恢復保存值。

若有安裝 Dynmap，開啟跟隨會查詢 `/dynmap pause`、執行 `/dynmap pause all`，再查詢確認；
關閉跟隨則使用 `/dynmap pause none`。Dynmap 未安裝或指令失敗只會記錄警告，不會中止校時。

1.7.10 上 ProjectRed 的 Timer、State Cell 與多數機器使用 `totalWorldTime`，仍維持正常 tick 速度；
Sequencer 與 Solar Panel 使用 `worldTime`，因此會跟隨 24 小時日夜週期。

## 版本紀錄

- **0.6.0**
  - 改名為 Follow The Clock，指令改為 `/followtheclock`，簡寫 `/ftc`。
  - 跟隨開關改為 `/ftc on`、`/ftc off`。
  - `ntp`、`api` 指令併入 `source`：`/ftc source ntp [伺服器]`、`/ftc source api [網址]`。
  - 時間來源 `atos` 改名為 `api`，並公開 API 的 JSON 格式；只有 `seconds_since_midnight` 為必填，ATOS 時鐘 API 照常可用。
  - 相容舊版：設定檔、存檔、記錄檔名稱不變，設定檔裡的 `source=atos` 會視為 `api`，舊指令 `/ATOSWorldTime` 仍可使用。
- **0.5.1**：改用 GPL-3.0 授權（JAR 內的授權資訊一併更新），功能不變。
- **0.5.0**
  - ATOS 時鐘 API 列為正式的時間來源（`source atos`），新增 `api <網址>` 指令與 `apiUrl` 設定說明。
  - 模組不再內建 API 網址；要用的伺服器自行填入。0.3.0 升級的設定檔已有網址，會照常使用。
- **0.4.0**
  - 新增 NTP 時間來源（預設 `time.apple.com`）與伺服器本機時鐘來源。
  - 新增時區設定。
  - 設定可用設定檔或聊天室指令修改，新增 `source`、`ntp`、`timezone`、`reload` 指令。
  - 原版 `/time set`、`/time add` 會暫停跟隨並停在指定時間。
  - 新增 Minecraft 1.20.1 版（Forge／NeoForge／Fabric），給 RealTrainMod:Reborn 伺服器使用。
  - 1.7.10 版改為 Java 8 編譯。
- **0.3.0**：第一個正式版本。

## 授權

本專案以 [GNU GPL 3.0](LICENSE) 授權。
