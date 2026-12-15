# تقسيم المشروع على 4 أفراد — Smart University Management System

> الفكرة: كل فرد مسؤول عن **طبقة** (Layer)، والطبقات بتتكلم مع بعض من خلال **عقد ثابت** (Protocol + Models)
> بيتفقوا عليه في أول يوم. طول ما العقد ثابت، كل واحد يقدر يشتغل لوحده من غير ما يستنى التاني.

```
 [Member 1: GUI]  --(ServerConnection)-->  [Member 3: Networking + Threads]  --(DAO methods)-->  [Member 2: Database]
                         \______________ Member 4: Integration + Testing + Docs ______________/
```

---

## اليوم الأول (الكل مع بعض) — "العقد"
1. يتفقوا على أسماء العمليات (`LOGIN`, `GET_COURSES`, `REGISTER_COURSE` ...) → ملف `common/Protocol.java`.
2. يتفقوا على شكل الرسالة (Request / Response) → ملف `common/Request.java` و `common/Response.java`.
3. يتفقوا على أسماء الجداول والأعمدة → `database/schema.sql` (مسودة أولى).
4. يعملوا Git repo واحد وكل واحد يشتغل في الـ package بتاعه.

---

## Member 1 — GUI Developer (JavaFX)
**الملفات:** `src/client/*` (ما عدا `ServerConnection`)
| المهمة | التفاصيل |
|---|---|
| Login screen | `TextField` + `PasswordField` + validation (الخانات مش فاضية) + رسالة خطأ |
| Dashboard لكل role | Student / Instructor / Admin — كل واحد `TabPane` مختلف |
| Course list | `TableView` + خانة بحث (filter) |
| Course details | Instructor, schedule, available seats |
| Register / Drop | `Alert` للتأكيد + رسائل الخطأ |
| Profile + Grades | الطالب يعدل الإيميل والباسورد بس |
| Grade entry | المدرس يختار طالب ويدخل الدرجة |
| Admin screens | إضافة/تعديل/حذف users و courses + reports |
| **مهم** | أي طلب للسيرفر يتعمل في background thread ويرجع بـ `Platform.runLater` |

**يقدر يبدأ إمتى؟** من أول يوم — يعمل fake `ServerConnection` بيرجع بيانات ثابتة لحد ما Member 3 يخلص.

## Member 2 — Database Developer (MySQL + JDBC)
**الملفات:** `database/schema.sql`, `src/server/db/*`
| المهمة | التفاصيل |
|---|---|
| Schema | 6 جداول + Primary/Foreign keys + constraints |
| منع التكرار | `UNIQUE(student_id, course_id)` في enrollments |
| Sample data | admin + مدرسين + طلاب + كورسات للتجربة |
| DAO classes | `UserDAO`, `CourseDAO`, `EnrollmentDAO`, `GradeDAO`, `ReportDAO` |
| Security | `PreparedStatement` في كل query + password hashing (SHA-256) |
| Transactions | التسجيل في كورس (check seats + insert) في transaction واحدة |

**يقدر يبدأ إمتى؟** من أول يوم — بيختبر الـ DAOs بـ `main()` صغيرة من غير سيرفر.

## Member 3 — Networking + Multithreading Developer
**الملفات:** `src/common/*`, `src/server/ServerMain.java`, `src/server/ClientHandler.java`, `src/client/ServerConnection.java`
| المهمة | التفاصيل |
|---|---|
| Server | `ServerSocket` على port 5050 + `ExecutorService` (thread pool) |
| ClientHandler | thread لكل client: يقرأ request → ينادي الـ DAO → يبعت response |
| Protocol | `DataInputStream` / `DataOutputStream` + `writeUTF` |
| Client side | `ServerConnection` فيها `send(Request)` |
| Errors | invalid request, client disconnect فجأة, server مش شغال |
| Security | كل عملية تتأكد إن الـ role مسموح له (طالب ميقدرش يعمل `ADD_COURSE`) |
| Bonus | قائمة الـ connected users |

**يقدر يبدأ إمتى؟** من أول يوم — بيعمل echo server الأول، وبعدين يوصل بالـ DAOs.

## Member 4 — Integration + Testing + Documentation
**الملفات:** `README.md`, `test/*`, `.vscode/*`, scripts
| المهمة | التفاصيل |
|---|---|
| Setup | يجهز VS Code / JavaFX / MySQL connector على أجهزة الفريق |
| Integration | يوصل GUI ↔ Network ↔ DB ويحل المشاكل اللي بينهم |
| Concurrency test | برنامج بيشغل 10 threads بيحاولوا يسجلوا في آخر مقعد → لازم واحد بس ينجح |
| Testing | كل سيناريو: login غلط، تسجيل مكرر، كورس مليان، السيرفر وقع |
| Docs | README + شرح الـ protocol + screenshots + تحضير الـ demo |
| Bonus | audit log, export reports |

---

## الجدول الزمني المقترح (4 أسابيع)
| الأسبوع | الكل |
|---|---|
| 1 | العقد + schema + echo server + شاشة Login شكلها بس |
| 2 | DAOs + سيرفر حقيقي + شاشات الطالب |
| 3 | شاشات المدرس والأدمن + integration |
| 4 | testing (خصوصاً آخر مقعد) + bonus + تحضير الـ demo |

> **ملحوظة:** المشروع ده متبني كامل في الفولدر ده بالترتيب ده بالظبط، فتقدر تقرأ كل جزء
> كأنك الـ member المسؤول عنه. ابدأ بـ `database/` ثم `src/common/` ثم `src/server/` ثم `src/client/`.
