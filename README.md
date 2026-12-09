# Dashboard ข้อมูลประชากรจังหวัดนนทบุรี

เว็บแอปสำหรับโหลดและแสดงข้อมูลประชากรจังหวัดนนทบุรี โดยพัฒนาต่อยอดจากโครงงานใน [รายงานโครงการ](./Project_OOP_Group3_Sec3.pdf) และจัดโครงสร้างเป็น Spring Boot MVC

![หน้า Dashboard](Dashboard.png)
![หน้า Dashboard](Dashboard2.png)

## ความสามารถ

- โหลดข้อมูลจาก API ของ data.go.th ใน thread แยก เพื่อไม่ให้เว็บเซิร์ฟเวอร์รอ API ก่อนเริ่มให้บริการ
- ตั้ง connect timeout 10 วินาที/read timeout 30 วินาที; หาก API ใช้งานไม่ได้จะใช้ snapshot ใน `src/main/resources/data/population-snapshot.json` ก่อนข้อมูลตัวอย่าง หากไม่มี snapshot จึงลองโหลดใหม่อัตโนมัติสูงสุด 3 ครั้ง เว้นครั้งละ 10 วินาที
- อัปเดต snapshot ก่อน deploy ด้วย `.\scripts\fetch-population-snapshot.ps1`; สคริปต์ตรวจว่าดาวน์โหลดข้อมูลครบก่อนเขียนทับไฟล์เดิม
- กรองข้อมูลในตารางตามปี พื้นที่ เพศ อำเภอ และคำค้น พร้อม pagination ฝั่งเซิร์ฟเวอร์ (20, 50 หรือ 100 แถวต่อหน้า)
- ส่งออก CSV ตามตัวกรอง โดยไม่จำกัดเฉพาะหน้าที่กำลังแสดง
- เพิ่ม ลบ รีโหลด และเคลียร์ข้อมูลผ่านหน้า Dashboard; เปิดโหมดเดโมแบบอ่านอย่างเดียวได้ด้วย `APP_DEMO_MODE=true`
- แสดง KPI และกราฟสรุปตามปีล่าสุดที่มีในข้อมูล ส่วนตารางเริ่มต้นแสดงทุกปีและเลือกกรองปีได้
- แสดงกราฟพีระมิดประชากรตามช่วงอายุ และกราฟแนวโน้มประชากร/สัดส่วนผู้สูงอายุรายปี

> แอปเก็บข้อมูลในหน่วยความจำ (in-memory) การเพิ่มหรือลบข้อมูลจะไม่คงอยู่หลังปิดหรือเริ่มแอปใหม่

การโหลดอัตโนมัติตั้งค่าด้วย `app.auto-load` (ค่าเริ่มต้น `true`) และปิดไว้สำหรับ tests ด้วย `app.auto-load=false` ใน `src/test/resources/application.properties`

Snapshot เป็นสำเนาข้อมูลสาธารณะจาก API สำหรับ fallback เท่านั้น ไม่ได้ทำให้การเชื่อมต่อ API จาก Render สำเร็จ และอาจล้าสมัยได้ ควรสร้าง snapshot ใหม่ก่อน deploy เมื่อ API ต้นทางเข้าถึงได้

โหมดเดโมตั้งค่าด้วย `app.demo-mode` (ค่าเริ่มต้น `false`, กำหนดผ่าน environment variable `APP_DEMO_MODE`). เมื่อเปิด โหมดนี้ปิดการแก้ไขข้อมูลทั้งในหน้าเว็บและฝั่งเซิร์ฟเวอร์ โดยอนุญาตให้ลองโหลดใหม่ได้เฉพาะเมื่อสถานะโหลดเป็น `FAILED`

## เทคโนโลยีและโครงสร้าง

- Java 17 และ Spring Boot 3.5.3
- Spring MVC สำหรับ Controller และ Thymeleaf สำหรับหน้าเว็บ
- Chart.js สำหรับกราฟบางส่วน; CSS และ JavaScript ของ Dashboard อยู่ใน `src/main/resources`
- Repository ใช้หน่วยความจำ ไม่มีฐานข้อมูล และไม่มีการใช้ JPA หรือ JdbcTemplate
- JUnit 5 สำหรับทดสอบการประมวลผลข้อมูลและ pagination โดยไม่เรียก API จริง

โครงสร้างหลัก:

```text
src/main/java/com/group3/nonthaburi/
├── NonthaburiApplication.java
└── population/
    ├── controller/   # หน้า Dashboard และ REST API สถิติ
    ├── model/        # ระเบียน ตัวกรอง และ response/view models
    ├── repository/   # สัญญา repository และ in-memory implementation
    ├── service/      # โหลดข้อมูล กรอง คำนวณสถิติ และส่งออก CSV
    └── util/         # การแปลงอายุและช่วงวัย

src/main/resources/
├── application.properties
├── static/css/dashboard.css
└── templates/dashboard.html
```

## เริ่มใช้งาน

ต้องติดตั้ง JDK 17 ขึ้นไปและ Apache Maven จากนั้นรันคำสั่งในโฟลเดอร์โปรเจกต์:

```powershell
mvn spring-boot:run
```

เปิด [http://localhost:8080](http://localhost:8080) ในเบราว์เซอร์

รันทดสอบทั้งหมดด้วย:

```powershell
mvn test
```

## รันด้วย Docker

สร้าง image:

```powershell
docker build -t nonthaburi-population .
```

เริ่ม container โดยกำหนดพอร์ต `9090` และตรวจ health endpoint:

```powershell
docker run --rm --name nonthaburi-population -e PORT=9090 -p 9090:9090 nonthaburi-population
```

เปิด PowerShell อีกหน้าต่างแล้วเรียก:

```powershell
Invoke-RestMethod http://localhost:9090/health
```

ควรได้รับข้อความ `OK` และสถานะ HTTP 200

## API สถิติ

- `GET /api/stats/pyramid?year=&district=` — ข้อมูลกราฟพีระมิด แบ่งตามช่วงอายุและเพศ หากไม่ส่งปีจะใช้ปีล่าสุด และหากไม่ส่งอำเภอจะใช้ข้อมูลทั้งจังหวัด
- `GET /api/stats/trend?district=` — จำนวนประชากรและสัดส่วนผู้สูงอายุของแต่ละปีที่มีข้อมูล รองรับทั้งระดับจังหวัดและอำเภอ

## แหล่งข้อมูลและเอกสารอ้างอิง

- [API ข้อมูลประชากรจาก data.go.th (เปิดผลลัพธ์ JSON)](https://data.go.th/api/3/action/datastore_search?resource_id=731f29c0-be47-45b0-8a04-7629574c34ca&limit=20000) — API ที่กำหนดไว้ใน `population.api.url`
- [เว็บไซต์ data.go.th](https://data.go.th/)
- [รายงานโครงงาน](./Project_OOP_Group3_Sec3.pdf)
- [เอกสาร Chart.js](https://www.chartjs.org/docs/latest/)

เปลี่ยน URL ของ API ได้ที่ `population.api.url` ใน `src/main/resources/application.properties`
