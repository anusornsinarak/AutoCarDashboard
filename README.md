# Auto Car Dashboard (Android + Android Auto)

โปรเจกต์แอปพลิเคชัน Android (Kotlin) แบบ **Dual-Mode** ที่ทำงานได้ทั้ง:
1. **Car Mode Dashboard** บนมือถือ / แท็บเล็ต / จอ Android ติดรถยนต์ (รองรับทั้งแนวตั้งและแนวนอนแบบ Split Cockpit)
2. **Android Auto Projection** ผ่าน `androidx.car.app` (`CarAppService`) เพื่อแสดงผลบนหน้าจอรถยนต์ที่รองรับ Android Auto

## ดาวน์โหลดเวอร์ชันล่าสุด (สแกน QR Code ได้เลย!)

สแกน QR Code ด้านล่างด้วยกล้องมือถือ Android เพื่อดาวน์โหลด **`app-debug.apk`** และติดตั้งได้ทันที (ไม่ต้องแตกไฟล์ ZIP และไม่ต้องล็อกอิน GitHub):

![QR Code Download APK](https://github.com/anusornsinarak/AutoCarDashboard/releases/download/latest/apk-qr-code.png)

- **ลิงก์ดาวน์โหลดโดยตรง:** [app-debug.apk](https://github.com/anusornsinarak/AutoCarDashboard/releases/latest/download/app-debug.apk)
- **หน้า Releases ทั้งหมด:** [Latest Release](https://github.com/anusornsinarak/AutoCarDashboard/releases/latest)

## ฟีเจอร์หลัก
- **นาฬิกาและวันที่แบบเรียลไทม์** (ภาษาไทย)
- **มาตรวัดความเร็ว GPS (Speedometer)** พร้อมแถบสีเปลี่ยนตามช่วงความเร็ว (ฟ้า → ส้ม → แดง)
- **ข้อมูลทริป:** ความเร็วสูงสุด, ความเร็วเฉลี่ย, ระยะทางสะสม และปุ่มรีเซ็ตทริป
- **สลับหน่วยความเร็ว** กม./ชม. ↔ ไมล์/ชม. และปุ่มเปิดหน้าจอค้างไว้ระหว่างขับรถ
- **ทางลัดด่วน:** เปิด Google Maps, แอปฟังเพลง, แป้นโทรศัพท์ และสั่งงานด้วยเสียง
- **สถานที่ใช้บ่อย (Favorite Places):** เพิ่ม / ลบสถานที่โปรด พร้อมเลือกหมวดหมู่ (บ้าน, ที่ทำงาน, ปั๊มน้ำมัน, ร้านอาหาร, ที่จอดรถ, อื่นๆ) บันทึกถาวรในเครื่อง และแตะเพื่อนำทางได้ทันที
- **หน้าจอ Android Auto (`CarAppService`):**
  - `DashboardCarScreen` (`GridTemplate`) — แสดงความเร็วปัจจุบัน + ทางลัดค้นหาปั๊มน้ำมัน/ร้านอาหาร/ที่จอดรถ/นำทาง
  - `PlacesCarScreen` (`ListTemplate`) — ดึงสถานที่ใช้บ่อยชุดเดียวกับในแอปมือถือมาแตะนำทางบนจอรถได้ทันที
  - `TripCarScreen` (`PaneTemplate`) — แสดงความเร็วสูงสุด/เฉลี่ย/ระยะทางทริป และรีเซ็ตทริปได้จากจอรถ

## วิธี Build ไฟล์ `.apk` ออนไลน์ด้วย GitHub Actions (ไม่ต้องลง Android SDK)

1. สร้าง Repository ใหม่บน [GitHub](https://github.com/new) (ตั้งชื่อ เช่น `AutoCarDashboard`)
2. อัปโหลดไฟล์ทั้งหมดในโฟลเดอร์ `AutoCarDashboard` (รวมโฟลเดอร์ `.github/workflows/build-apk.yml`) ขึ้นไปที่ branch `main`
   - หรือใช้คำสั่ง Git:
     ```bash
     cd AutoCarDashboard
     git init
     git add .
     git commit -m "Initial Auto Car Dashboard project"
     git branch -M main
     git remote add origin https://github.com/<USERNAME>/<REPO_NAME>.git
     git push -u origin main
     ```
3. เปิดแท็บ **Actions** บน GitHub → เลือก workflow **Build Android Auto Car APK** (จะรันให้อัตโนมัติเมื่อ push หรือกด **Run workflow** เองได้)
4. รอประมาณ 2–4 นาทีจนขึ้นเครื่องหมายถูกสีเขียว
5. เลื่อนลงไปที่หัวข้อ **Artifacts** แล้วดาวน์โหลด **`AutoCarDashboard-debug-apk`**
6. แตกไฟล์ ZIP จะได้ไฟล์ **`app-debug.apk`** นำไปติดตั้งลงมือถือหรือจอ Android ติดรถยนต์ได้เลย

## วิธีให้แอปแสดงบน Android Auto (สำหรับไฟล์ APK ที่ติดตั้งเอง)

เนื่องจาก Android Auto จะซ่อนแอปที่ไม่ได้ดาวน์โหลดจาก Google Play ตามค่าเริ่มต้น:
1. เปิดแอป **ตั้งค่า (Settings)** บนมือถือ → ค้นหา **Android Auto**
2. เลื่อนลงไปล่างสุด แตะที่ **เวอร์ชัน (Version)** ซ้ำๆ ประมาณ 10 ครั้งเพื่อเปิด **โหมดนักพัฒนา (Developer mode)**
3. แตะไอคอนจุด 3 จุดมุมขวาบน → **การตั้งค่าสำหรับนักพัฒนา (Developer settings)**
4. ติ๊กถูกที่ **Unknown sources (แหล่งที่ไม่รู้จัก)**
5. เสียบสายหรือเชื่อม Android Auto กับรถ → แอป **Auto Car Dashboard** จะปรากฏในหน้าเมนูแอปบนจอรถ

> **หมายเหตุ:** แอปนี้สร้างไฟล์แบบ `debug` APK เพื่อให้ติดตั้งทดสอบได้ทันทีโดยไม่ต้องสร้าง keystore หากต้องการเผยแพร่ขึ้น Google Play ให้สร้าง Release Keystore และจำกัดการเชื่อมต่อ `HostValidator` เฉพาะโฮสต์ที่ได้รับอนุญาต (โค้ดใน `AutoCarAppService.kt` เตรียมเงื่อนไขแยกโหมด Debug/Release ไว้ให้เรียบร้อยแล้ว)

## โครงสร้างโปรเจกต์
```text
AutoCarDashboard/
├── .github/workflows/build-apk.yml      # GitHub Actions สำหรับ build .apk
├── app/
│   ├── build.gradle.kts                 # ตั้งค่า SDK 35 + Car App Library 1.7.0
│   └── src/main/
│       ├── AndroidManifest.xml          # สิทธิ์ GPS + CarAppService + automotive_app_desc
│       ├── java/com/maru/autocardashboard/
│       │   ├── MainActivity.kt          # แดชบอร์ดหลักบนมือถือ/จอติดรถ
│       │   ├── car/                     # ส่วนเชื่อมต่อ Android Auto
│       │   │   ├── AutoCarAppService.kt
│       │   │   ├── AutoCarSession.kt
│       │   │   ├── DashboardCarScreen.kt
│       │   │   ├── PlacesCarScreen.kt
│       │   │   └── TripCarScreen.kt
│       │   ├── data/                    # โมเดลข้อมูล + SharedPreferences + Telemetry
│       │   ├── ui/                      # SpeedGaugeView + FavoritePlaceAdapter
│       │   └── util/                    # ตัวเปิดแอปนำทาง/เพลง/โทรศัพท์/เสียง
│       └── res/
│           ├── layout/                  # UI แนวตั้ง
│           ├── layout-land/             # UI แนวนอนแบบ Cockpit สำหรับจอรถ
│           ├── drawable/                # ไอคอนเวกเตอร์ทั้งหมด
│           ├── values/                  # สี, ข้อความภาษาไทย, ธีม Dark Mode
│           └── xml/automotive_app_desc.xml
├── build.gradle.kts
└── settings.gradle.kts
```
