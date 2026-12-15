# ATOSWorldTime 功能與使用說明書

版本：0.5.1  
環境：
- Minecraft 1.7.10：Forge 10.13.4.1614
- Minecraft 1.20.1：Forge 47.1 以上／NeoForge 1.20.1（使用 Forge 版），或 Fabric；都需要 Architectury API 9.2.14 以上，Fabric 版另需 Fabric API

型態：伺服器端模組

> 第一次放入正式伺服器前，請先備份世界並完成開關、重啟與斷線測試。

## 安裝與啟用

1. 關閉伺服器並備份世界。
2. 將對應版本的 JAR 放入伺服器的 `mods` 資料夾：
   - 1.7.10：`ATOSWorldTime-1.7.10-0.5.1.jar`
   - 1.20.1 Forge／NeoForge：`ATOSWorldTime-1.20.1-forge-0.5.1.jar`
   - 1.20.1 Fabric：`ATOSWorldTime-1.20.1-fabric-0.5.1.jar`
3. 移除所有舊版 ATOSWorldTime JAR 後啟動伺服器。
4. 以 OP 或主控台執行 `/ATOSWorldTime status`，確認時間來源與時區。
5. 需要時先設定時區，例如 `/ATOSWorldTime timezone Asia/Taipei`。
6. 執行 `/ATOSWorldTime follow on` 開始跟隨。

客戶端不需要安裝。所有指令需要 Minecraft 權限等級 2。

從 0.3.0 升級的 1.7.10 伺服器會維持原本的 ATOS 時鐘 API 與網址；要改用 NTP 請執行 `/ATOSWorldTime source ntp`。

## 指令

**開關與狀態**

| 指令 | 功能 |
|---|---|
| `/ATOSWorldTime status` | 顯示跟隨狀態、時間來源、時區、校時間隔、最近一次讀數與誤差。 |
| `/ATOSWorldTime follow on` | 保存原本遊戲規則、開啟跟隨並立即同步；被 `/time` 暫停時也用它恢復。 |
| `/ATOSWorldTime follow off` | 關閉跟隨並恢復原本的 `doDaylightCycle`。 |
| `/ATOSWorldTime sync` | 立即重新讀取時間來源。 |
| `/ATOSWorldTime reload` | 重新讀取設定檔。 |

**時間來源**：`source` 決定「用哪一個」來源；`ntp`、`api` 只設定該來源要連到哪裡，**不會切換來源**。

| 指令 | 功能 |
|---|---|
| `/ATOSWorldTime source <ntp\|system\|atos>` | 切換要用的時間來源：NTP 伺服器、伺服器本機時鐘或 ATOS 時鐘 API。 |
| `/ATOSWorldTime ntp <伺服器>` | 設定 `ntp` 來源連哪台 NTP 伺服器，例如 `time.apple.com`、`time.google.com`、`pool.ntp.org`、`time.stdtime.gov.tw`。 |
| `/ATOSWorldTime api <網址>` | 設定 `atos` 來源的 API 網址（`http://` 或 `https://` 開頭）。 |

**其他設定**

| 指令 | 功能 |
|---|---|
| `/ATOSWorldTime timezone <時區>` | 設定時區，例如 `Asia/Taipei`、`Asia/Tokyo`、`UTC+8`；`default` 表示使用伺服器電腦的時區。`atos` 來源不使用時區。 |
| `/ATOSWorldTime interval <秒數>` | 設定校時間隔，範圍 5～3600 秒。 |

指令不分大小寫，也可使用 `/atosworldtime`；按 Tab 可補完子指令、常用 NTP 伺服器與時區名稱。
用指令修改的設定會立即生效，並寫回設定檔。

## 時間來源

- **NTP（預設）**：向 NTP 伺服器（預設 Apple 的 `time.apple.com`）查詢標準時間。為了不頻繁打擾公用伺服器，
  預設每 15 分鐘才查一次，其間以測得的時差修正伺服器本機時鐘，所以即使伺服器電腦的時鐘不準也沒關係。
  查詢失敗時，24 小時內會沿用上次測得的時差，並在 `status` 顯示 `lastNtpError`。
- **system**：直接使用伺服器電腦的時鐘，不需要網路；電腦時鐘不準時世界時間也會跟著偏。
- **atos**：跟隨 ATOS 系統的時鐘 API，世界時間會與 ATOS 的營運時間一致（包含 ATOS 端設定的時差，
  本模組的時區設定不適用）。模組**沒有內建網址**，需要使用的伺服器請向 ATOS 管理者取得網址後自行填入：

  ```text
  /ATOSWorldTime api <網址>
  /ATOSWorldTime source atos
  ```

  也可以在設定檔填 `apiUrl` 與 `source=atos` 後 `reload`。未填網址時無法切換到 `atos`；
  `status` 會顯示 `api=` 目前的網址，以及 ATOS 回傳的 `version` 與 `offset`。

NTP 使用 UDP 123 埠；若伺服器防火牆封鎖對外 UDP，請改用 `system` 或開放該埠。

## 時區

世界時間依設定的時區換算「現在幾點」。未設定時使用伺服器電腦的時區（`status` 會顯示 `(server default)`）。
時區可用 IANA 名稱（`Asia/Taipei`），會自動處理夏令時間；也可用固定時差（`UTC+8`、`+09:00`）。
換時區時差距若很大，世界時間會直接往前跳到新的時刻。

## 用原版 /time 調整時間

跟隨開啟時，管理員執行原版 `/time set day`、`/time set 6000`、`/time add 1000`（1.20.1 另有 `noon`、`midnight`
與 `1d` 等單位）會：

1. 自動暫停跟隨，恢復原本的 `doDaylightCycle`；
2. 讓原版指令照常把時間設到指定值；
3. 在聊天室告知執行者已暫停。

暫停狀態會隨世界保存，`status` 顯示 `follow=PAUSED (by /time)`。之後執行 `/ATOSWorldTime follow on` 即恢復跟隨，
世界時間會走到現實時間；`follow off` 則改為一般關閉。`/time query` 不受影響。

其他模組直接改寫世界時間（不是透過 `/time` 指令）時，跟隨不會暫停，模組會記錄警告並拉回正確時間。

## 時間跟隨

- 現實 00:00 對應 Minecraft 午夜；換算會處理 Minecraft 時間值 0 代表 06:00 的偏移。
- 一個現實日映射為 24000 個 Minecraft 時間刻度，約每 3.6 秒前進一格。
- 只控制主世界的時間，不修改總遊戲時間（`totalWorldTime`／`gameTime`）或伺服器 tick 速度。
- 小於 4 秒的誤差不動；中等誤差以 0～2 倍天空速度平滑修正。
- 大於 `max(60 秒, 校時間隔 × 2)` 的誤差直接校正並通知在線管理員。
- 若目標時刻看似在過去，會向前走到下一天的相同時刻，避免世界時間倒退。

## 開關行為

`follow on` 會保存當下 `doDaylightCycle`，將其設為 `false`，保存跟隨狀態並開始同步。
若有 Dynmap，也會暫停 Full/Radius 與 Update 渲染。

`follow off` 會停止跟隨、恢復先前保存的 `doDaylightCycle`，並以 `/dynmap pause none` 恢復 Dynmap 渲染。

正常關服時，模組會暫時恢復原本遊戲規則；下次啟動若跟隨仍為開啟，會重新套用。
移除模組前請先執行 `follow off` 並正常關服。

## 設定檔

設定可以直接改檔案再執行 `/ATOSWorldTime reload`（或重開伺服器），也可以用上面的聊天室指令修改。

- 1.7.10：`config/atosworldtime.cfg`（Forge 設定檔格式）
- 1.20.1：`config/atosworldtime.properties`（每行 `名稱=值`，`#` 開頭為註解）

| 設定 | 預設值 | 說明 | 對應指令 |
|---|---:|---|---|
| `source` | `ntp` | 時間來源：`ntp`、`system` 或 `atos`。 | `source` |
| `apiUrl` | 空白 | ATOS 時鐘 API 網址，`source=atos` 時使用；沒有預設值。 | `api` |
| `ntpServer` | `time.apple.com` | NTP 伺服器，可加 `:埠號`。 | `ntp` |
| `timeZone` | 空白 | 時區；空白為伺服器電腦的時區。 | `timezone` |
| `syncIntervalSeconds` | `30` | 校時間隔（5～3600）。 | `interval` |
| `ntpRefreshSeconds` | `900` | 實際查詢 NTP 的間隔（64～86400）。 | |
| `deadbandSeconds` | `4` | 肉眼不易察覺的小誤差死區。 | |
| `minimumHardSyncSeconds` | `60` | 大幅直接校正最低門檻。 | |
| `connectTimeoutMillis` | `5000` | 連線逾時。 | |
| `readTimeoutMillis` | `5000` | 回應逾時，也用於 NTP。 | |
| `staleAfterSeconds` | `300` | 超過此秒數沒有成功讀數即標示過期。 | |
| `syncSummaryIntervalSeconds` | `300` | 正常同步摘要的紀錄間隔；`0` 可停用。 | |

1.7.10 的設定檔中，`source`、`ntpServer`、`timeZone`、`apiUrl`、`syncIntervalSeconds`、`ntpRefreshSeconds`、
`deadbandSeconds`、`minimumHardSyncSeconds` 在 `clock` 分類，逾時與過期設定在 `network` 分類，
摘要間隔在 `logging` 分類。

## 紀錄與效能

診斷紀錄位於 `logs/ATOSWorldTime.log`。單檔達 5 MiB 會輪替，最多保留三個舊檔。
紀錄器使用 512 筆非阻塞背景佇列；磁碟寫入失敗只會停用獨立紀錄，不會停止伺服器。

時間查詢使用單一低優先權 daemon 執行緒，同時最多一個請求，並有逾時限制。
查詢錯誤不會讓伺服器主執行緒等待，也不會亂改世界時間。

## 故障排除

- **等待資料或資料過期：**用 `status` 查看 `lastError`；NTP 請確認伺服器可對外連 UDP 123 埠與 DNS，
  或改用其他 NTP 伺服器、`source system`，再執行 `sync`。使用 `atos` 時請確認 `api=` 網址正確、伺服器連得到。
- **時間差了整數小時：**時區不對，用 `status` 看 `zone=`，再用 `timezone` 修正。
- **管理員用 /time 後時間不再跟隨：**這是預期的暫停行為，執行 `follow on` 恢復。
- **關閉後時間仍不流動：**若開啟前就是 `doDaylightCycle=false`，恢復為 false 是預期結果。
- **時間突然跳動：**查看紀錄是否為首次同步、大幅校時、改時區或其他模組改動時間。
- **Dynmap 未暫停：**檢查紀錄中的「執行前狀態」（`Dynmap state before`）、
  「指令結果」（`command result`）與「執行後狀態」（`state after`）。

## 已知限制

- 只控制主世界。
- 使用固定週期校時，沒有主動通知。
- 跟隨期間若其他功能持續改寫世界時間，可能互相拉扯。
- Dynmap 的縮遠圖層處理（紀錄中顯示為 `Zoom out processing`）沒有手動暫停模式，通常仍保持運作。

## 驗收清單

- [ ] 模組正常載入且 `status` 可取得時間。
- [ ] `source ntp`、`source system` 與 `timezone` 切換後時間正確。
- [ ] 使用 ATOS 時鐘時，`api <網址>` 與 `source atos` 後時間正確；未填網址時拒絕切換。
- [ ] 改設定檔後 `reload` 生效；用指令改的設定會寫回設定檔。
- [ ] 跟隨中執行 `/time set day` 會暫停並停在白天，`follow on` 後恢復。
- [ ] 分別從 `doDaylightCycle=true` 與 `false` 開啟，關閉後皆恢復原狀。
- [ ] 重啟後跟隨／暫停狀態符合預期。
- [ ] Dynmap 的兩類渲染會隨跟隨開關暫停及恢復。
- [ ] 網路中斷時伺服器不卡住、不崩潰。
- [ ] 正式部署前完成世界備份及還原演練。
