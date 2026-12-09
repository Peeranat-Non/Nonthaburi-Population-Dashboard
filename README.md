# Nonthaburi Population Dashboard

แดชบอร์ดข้อมูลประชากรนนทบุรีที่ปรับเป็นเว็บแอป Spring Boot MVC แทน Java Swing

## เริ่มใช้งาน

- ต้องติดตั้ง JDK 17 ขึ้นไป และ Apache Maven
- รันจากโฟลเดอร์โปรเจกต์ด้วย `mvn spring-boot:run`
- เปิด `http://localhost:8080`
- ใช้ `mvn test` เพื่อรันทดสอบ

เมื่อเริ่มแอป ระบบจะลองโหลดข้อมูลประชากรจังหวัดนนทบุรีจาก API ของ data.go.th หาก API ใช้งานไม่ได้หรือไม่มีข้อมูลที่อ่านได้ จะใช้ข้อมูลตัวอย่างใน `PopulationDataProvider` แทน ข้อมูลที่เพิ่มหรือลบจัดเก็บในหน่วยความจำและจะหายเมื่อปิดแอป

## โครงสร้าง MVC และโมดูล

- `population/controller/PopulationController.java` — รับคำขอเว็บ แสดง Dashboard และจัดการเพิ่ม/ลบ/โหลด/เคลียร์/ส่งออกข้อมูล
- `population/service/PopulationService.java` — กรองข้อมูล คำนวณยอดสรุป/กราฟ และประสานงานกับ Repository
- `population/service/PopulationDataProvider.java` — เรียก API ภายนอก แปลง JSON และเตรียมข้อมูลตัวอย่างสำรอง
- `population/repository/` — สัญญา Repository และที่เก็บข้อมูลในหน่วยความจำ
- `population/model/` — โมเดลข้อมูล ตัวกรอง และข้อมูลสรุปที่ส่งให้หน้าเว็บ
- `src/main/resources/templates/dashboard.html` — View ด้วย Thymeleaf
- `src/main/resources/static/css/dashboard.css` — รูปแบบหน้าเว็บ
- `NonthaburiApplication.java` — จุดเริ่มต้น Spring Boot และโหลดข้อมูลเริ่มต้น

เพิ่มหรือเปลี่ยน URL ของ API ได้ที่ `population.api.url` ใน `src/main/resources/application.properties`
