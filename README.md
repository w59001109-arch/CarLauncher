# CarLauncher 車機桌面｜V9 通用版

適用於 Android 10 以上、允許安裝 APK 的車機和手機。橫向桌面整合地圖、音樂控制、常用 App 捷徑和選用的 OBD 車況顯示。

**[下載 V9 通用版 1.0.0 Beta 2（APK）](https://raw.githubusercontent.com/w59001109-arch/CarLauncher/main/downloads/V9-Universal-1.0.0-beta2.apk)** · [安裝與設定說明](universal/README.txt) · [回報問題](https://github.com/w59001109-arch/CarLauncher/issues)

## 第一次試用

1. 停妥車輛，下載 APK 後點開安裝。若用手機下載，可用 USB 隨身碟把 APK 複製到車機安裝。
2. 開啟「V9 通用版」，先試用內建地圖。需要跟車時再授予精確定位。長按捷徑可換 App。
3. 確認操作正常後，可從「V9 設定」選擇設為預設桌面。要還原時，在 Android 系統的預設應用程式中選回原桌面。

套件名稱為 `tw.hrv.v9.universal`，可與 HR-V 專用版並存。Beta 1 使用者可直接更新。回報問題時請附車機型號、Android 版本、導航 App 和重現步驟，截圖請遮住住址與車牌。

## 功能與相容性

- **導航**　內建地圖提供跟車及台灣地點搜尋，逐向導航由外部 App 處理。左側視窗需韌體與導航 App 支援。若不相容，可改用全螢幕。
- **音樂與提醒**　音樂同步和神盾提醒需要通知存取權，這項權限也允許讀取其他通知，可略過。
- **車況**　預設使用 GPS 車速與本趟里程。OBD 需另配 ELM327 藍牙裝置。HR-V 油耗僅供相容的 FYT 車機和 Honda 解碼器使用。
- **網路服務**　地圖圖磚來自 [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright)，搜尋文字會送往 [Photon](https://photon.komoot.io/)。使用外部導航時，所選 App 會收到目的地資訊。

## 自行編譯

在 macOS 或 Linux 準備 Bash、JDK 17、zip、Python 3、Android SDK Platform 34 與 Build Tools 34.0.0。將 ANDROID_HOME 指向 SDK 根目錄，確定 java 和 javac 可從命令列執行。在專案根目錄執行以下指令。

```bash
bash universal/test.sh
bash build.sh
```

輸出為 `build/CarLauncher-debug.apk`。首次編譯會在本機產生測試簽章。請保留自己的金鑰供後續更新使用。自行簽署的版本與下載版簽章不同，無法直接覆蓋安裝。

Beta 2 下載檔 SHA-256 為 `49c663e18fa46273f7597d9db4e09880950cd8f1b732f77fa9065b85634d8fd4`。

## 授權

本專案原始碼採用 [MIT 授權](LICENSE)。歡迎修改、分享及商用，散布時請保留版權及授權聲明。地圖資料、外部服務與第三方 App 各依其授權條款使用。
