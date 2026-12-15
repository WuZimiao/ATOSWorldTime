# ATOSWorldTime 快速上手

讓 Minecraft 的白天黑夜跟著現實時間走。只裝在伺服器，玩家不用裝。
完整說明請看[功能與使用說明書](USAGE.zh-TW.md)。

## 1. 安裝

| 伺服器 | 放進 `mods` 的檔案 | 另外需要 |
|---|---|---|
| 1.7.10 Forge | `ATOSWorldTime-1.7.10-0.5.0.jar` | 無 |
| 1.20.1 Forge／NeoForge | `ATOSWorldTime-1.20.1-forge-0.5.0.jar` | Architectury API |
| 1.20.1 Fabric | `ATOSWorldTime-1.20.1-fabric-0.5.0.jar` | Architectury API、Fabric API |

先備份世界、移除舊版 ATOSWorldTime，再啟動伺服器。

## 2. 選時間來源（擇一）

以下指令都要 OP（權限等級 2），在遊戲聊天室或主控台輸入皆可。

- `source` 是**切換**用哪個來源（`ntp`／`system`／`atos`）。
- `ntp`、`api` 是**設定**那個來源連到哪裡，設定完不會自動切換。

**A. 用網路標準時間（預設，最常用）**

    /ATOSWorldTime timezone Asia/Taipei
    /ATOSWorldTime follow on

預設向 Apple 的 `time.apple.com` 校時。想換伺服器：`/ATOSWorldTime ntp time.google.com`。

**B. 用伺服器電腦自己的時鐘（不需要網路）**

    /ATOSWorldTime source system
    /ATOSWorldTime timezone Asia/Taipei
    /ATOSWorldTime follow on

**C. 跟 ATOS 系統的時鐘同步**

網址請向 ATOS 管理者索取。先填網址、再切換來源（沒填網址時無法切換）：

    /ATOSWorldTime api <網址>
    /ATOSWorldTime source atos
    /ATOSWorldTime follow on

時間以 ATOS 系統為準，不用設時區。

## 3. 確認

    /ATOSWorldTime status

看到 `follow=ON`、`target=` 是現在時間、沒有 `lastError` 就成功了。

## 常用操作

| 想做的事 | 指令 |
|---|---|
| 停止跟隨 | `/ATOSWorldTime follow off` |
| 恢復跟隨 | `/ATOSWorldTime follow on` |
| 立刻重新校時 | `/ATOSWorldTime sync` |
| 改完設定檔後套用 | `/ATOSWorldTime reload` |

## 要注意的事

- **用原版 `/time set`、`/time add` 會暫停跟隨**，時間停在你設的值；要恢復請 `follow on`。
- 時間差了整數小時，通常是時區沒設對，用 `timezone` 修正。
- 移除模組前，先 `follow off` 再正常關服，日夜循環才會恢復原狀。
- 設定檔：1.7.10 是 `config/atosworldtime.cfg`，1.20.1 是 `config/atosworldtime.properties`。
- 從 0.3.0 升級不用重設，原本的設定和跟隨狀態都會沿用。
