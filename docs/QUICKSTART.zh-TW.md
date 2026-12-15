# Follow The Clock 快速上手

讓 Minecraft 的白天黑夜跟著現實時間走。只裝在伺服器，玩家不用裝。
完整說明請看[功能與使用說明書](USAGE.zh-TW.md)。

## 1. 安裝

| 伺服器 | 放進 `mods` 的檔案 | 另外需要 |
|---|---|---|
| 1.7.10 Forge | `FollowTheClock-1.7.10-0.6.0.jar` | 無 |
| 1.20.1 Forge／NeoForge | `FollowTheClock-1.20.1-forge-0.6.0.jar` | Architectury API |
| 1.20.1 Fabric | `FollowTheClock-1.20.1-fabric-0.6.0.jar` | Architectury API、Fabric API |

先備份世界、移除舊版（包含舊名 `ATOSWorldTime-*.jar`），再啟動伺服器。

## 2. 選時間來源（擇一）

以下指令都要 OP（權限等級 2），在遊戲聊天室或主控台輸入皆可。`/ftc` 是 `/followtheclock` 的簡寫。

切換來源的格式是 `/ftc source <來源> [位置]`：後面接伺服器或網址就一起設定；不接就沿用上次存的。

**A. 用網路標準時間（預設，最常用）**

    /ftc timezone Asia/Taipei
    /ftc on

預設向 Apple 的 `time.apple.com` 校時。想換伺服器：`/ftc source ntp time.google.com`。

**B. 用伺服器電腦自己的時鐘（不需要網路）**

    /ftc source system
    /ftc timezone Asia/Taipei
    /ftc on

**C. 跟時鐘 API 同步（例如 ATOS）**

網址請向 API 提供者索取（ATOS 的網址請向 ATOS 管理者索取）。第一次要接網址：

    /ftc source api <網址>
    /ftc on

時間以 API 為準，不用設時區。想自己架 API，格式見說明書的[時鐘 API 格式](USAGE.zh-TW.md#時鐘-api-格式)。

## 3. 確認

    /ftc status

看到 `follow=ON`、`target=` 是現在時間、沒有 `lastError` 就成功了。

## 常用操作

| 想做的事 | 指令 |
|---|---|
| 停止跟隨 | `/ftc off` |
| 恢復跟隨 | `/ftc on` |
| 立刻重新校時 | `/ftc sync` |
| 改完設定檔後套用 | `/ftc reload` |

## 要注意的事

- **用原版 `/time set`、`/time add` 會暫停跟隨**，時間停在你設的值；要恢復請 `/ftc on`。
- 時間差了整數小時，通常是時區沒設對，用 `timezone` 修正。
- 移除模組前，先 `/ftc off` 再正常關服，日夜循環才會恢復原狀。
- 設定檔：1.7.10 是 `config/atosworldtime.cfg`，1.20.1 是 `config/atosworldtime.properties`（沿用舊名）。
- 從舊版 ATOSWorldTime 升級不用重設，原本的設定和跟隨狀態都會沿用；舊指令 `/ATOSWorldTime` 也還能用。
