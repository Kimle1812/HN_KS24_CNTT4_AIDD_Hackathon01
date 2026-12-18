# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:08** 
- **Họ và tên:Nguyễn Thị Kim Lệ**
- **Lớp:CNTT04**
- **Link repository GitHub:https://github.com/Kimle1812/HN_KS24_CNTT4_AIDD_Hackathon01**
- **Hệ điều hành:Windows**
- **Phiên bản Java, Node.js:**

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp buổi học bị rút ngắn do gia sư (mục 4.3):

```text
(Ghi tại đây)
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo học viên, xác nhận buổi)

Chạy trên backend `http://localhost:8080` và MySQL kiểm thử tách biệt có 22 buổi từ `init.sql` gốc. Script in HTTP status và rút gọn danh sách JSON thành số lượng cùng dãy ID theo đúng thứ tự API trả về.

```powershell
$api = 'http://localhost:8080/api'

function Invoke-Evidence($method, $path) {
  $lines = curl.exe -sS -X $method -w '\n%{http_code}' "$api$path"
  if ($LASTEXITCODE -ne 0) { throw "$method $path failed" }
  $statusCode = [int]$lines[-1]
  $body = ($lines[0..($lines.Count - 2)] -join "`n") | ConvertFrom-Json

  Write-Output "$method $path -> $statusCode"
  if ($body.PSObject.Properties['sessions']) {
    $sessions = @($body.sessions)
    Write-Output ("sessions = {0}, IDs = {1}" -f $sessions.Count, ($sessions.id -join ', '))
    if ($path -eq '/sessions') {
      $todaySessions = $sessions | Where-Object { $_.sessionDate -eq '2026-12-23' }
      Write-Output ('2026-12-23: ' + (($todaySessions | ForEach-Object { '#{0} {1}' -f $_.id, $_.startTime }) -join ', '))
    }
  } elseif ($body.PSObject.Properties['session']) {
    $body.session | Select-Object id,sessionDate,startTime,hours,price,status | ConvertTo-Json -Compress
  } else {
    $body | ConvertTo-Json -Compress
  }
}

Invoke-Evidence GET '/health'
Invoke-Evidence GET '/sessions'
Invoke-Evidence GET '/sessions?status=PENDING'
Invoke-Evidence GET '/sessions?studentId=3'
Invoke-Evidence GET '/sessions?status=CONFIRMED&studentId=1'
Invoke-Evidence GET '/sessions?studentId=abc'
Invoke-Evidence GET '/sessions?studentId=0'
Invoke-Evidence GET '/sessions?studentId='
Invoke-Evidence GET '/sessions?studentId=9223372036854775807'
Invoke-Evidence PATCH '/sessions/19/confirm'
Invoke-Evidence PATCH '/sessions/9223372036854775807/confirm'
Invoke-Evidence PATCH '/sessions/2/confirm'
Invoke-Evidence PATCH '/sessions/2/confirm'
Invoke-Evidence GET '/sessions?status=CONFIRMED&studentId=2'
```

```text
GET /health -> 200
{"today":"2026-12-23","ok":true}
GET /sessions -> 200
sessions = 22, IDs = 20, 18, 7, 8, 5, 9, 21, 4, 6, 1, 3, 2, 10, 11, 22, 19, 12, 13, 14, 15, 16, 17
2026-12-23: #1 09:00, #3 09:00, #2 18:00
GET /sessions?status=PENDING -> 200
sessions = 8, IDs = 20, 18, 7, 21, 4, 3, 2, 19
GET /sessions?studentId=3 -> 200
sessions = 5, IDs = 7, 3, 11, 19, 15
GET /sessions?status=CONFIRMED&studentId=1 -> 200
sessions = 2, IDs = 5, 1
GET /sessions?studentId=abc -> 400
{"error":"studentId must be a positive whole number"}
GET /sessions?studentId=0 -> 400
{"error":"studentId must be a positive whole number"}
GET /sessions?studentId= -> 400
{"error":"studentId must be a positive whole number"}
GET /sessions?studentId=9223372036854775807 -> 404
{"error":"Student not found"}
PATCH /sessions/19/confirm -> 409
{"error":"The session date has already passed"}
PATCH /sessions/9223372036854775807/confirm -> 404
{"error":"Session not found"}
PATCH /sessions/2/confirm -> 200
{"id":2,"sessionDate":"2026-12-23","startTime":"18:00","hours":2,"price":360000,"status":"CONFIRMED"}
PATCH /sessions/2/confirm -> 409
{"error":"Only pending sessions can be confirmed"}
GET /sessions?status=CONFIRMED&studentId=2 -> 200
sessions = 3, IDs = 6, 2, 10
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm giờ và lịch sử)

Chạy backend cổng `8080`, Vite cổng `5173` và MySQL kiểm thử tách biệt từ dữ liệu `init.sql` gốc. Ngày cấu hình `TODAY` là `2026-12-23`. Chạy các lệnh API theo thứ tự dưới đây vì ca sau có thể dùng trạng thái đã lưu từ ca trước.

```powershell
$api = 'http://localhost:8080/api'

function Invoke-ExtensionEvidence($method, $id, $expectedStatus, $body) {
  $url = "$api/sessions/$id/extensions"
  if ($method -eq 'POST') {
    $lines = $body | curl.exe -sS -X POST -H 'Content-Type: application/json' --data-binary '@-' -w '\n%{http_code}' $url
  } else {
    $lines = curl.exe -sS -w '\n%{http_code}' $url
  }
  if ($LASTEXITCODE -ne 0) { throw "$method $url failed" }
  $status = [int]$lines[-1]
  $response = ($lines[0..($lines.Count - 2)] -join "`n") | ConvertFrom-Json
  "$method /sessions/$id/extensions $body -> $status"
  if ($response.PSObject.Properties['session']) {
    [ordered]@{
      hours = $response.session.hours
      endTime = $response.session.endTime
      price = $response.session.price
      extensionCount = $response.session.extensionCount
      extensionFee = $response.session.extensionFee
      fee = $response.fee
      history = $response.history
    } | ConvertTo-Json -Compress -Depth 5
  } else {
    $response | ConvertTo-Json -Compress -Depth 5
  }
  if ($status -ne $expectedStatus) { throw "Expected $expectedStatus, received $status" }
}

Invoke-ExtensionEvidence GET 7 200
Invoke-ExtensionEvidence POST 1 409 '{"extraHours":1}'
Invoke-ExtensionEvidence POST 3 200 '{"extraHours":2}'
Invoke-ExtensionEvidence POST 8 200 '{"extraHours":2}'
Invoke-ExtensionEvidence POST 2 200 '{"extraHours":1}'
Invoke-ExtensionEvidence POST 2 409 '{"extraHours":1}'
Invoke-ExtensionEvidence POST 3 200 '{"extraHours":1}'
Invoke-ExtensionEvidence POST 3 409 '{"extraHours":1}'
Invoke-ExtensionEvidence POST 3 400 '{"extraHours":3}'
Invoke-ExtensionEvidence POST 3 400 '{"extraHours":"1"}'
Invoke-ExtensionEvidence POST 19 409 '{"extraHours":1}'
Invoke-ExtensionEvidence GET 3 200
Invoke-ExtensionEvidence GET 8 200
```

Kết quả API quan sát được. Phản hồi thành công được trích gọn các trường thời lượng, giờ kết thúc, tiền và lịch sử.

```text
GET /sessions/7/extensions  -> 200
{"history":[]}
POST /sessions/1/extensions {"extraHours":1} -> 409
{"error":"Student weekly hour limit exceeded"}
POST /sessions/3/extensions {"extraHours":2} -> 200
{"hours":3,"endTime":"12:00","price":250000,"extensionCount":1,"extensionFee":500000,"fee":500000,"history":[{"id":3,"oldEndTime":"10:00","newEndTime":"12:00","extraHours":2,"fee":500000,"extendedDate":"2026-12-23"}]}
POST /sessions/8/extensions {"extraHours":2} -> 200
{"hours":4,"endTime":"19:00","price":360000,"extensionCount":1,"extensionFee":450000,"fee":450000,"history":[{"id":4,"oldEndTime":"17:00","newEndTime":"19:00","extraHours":2,"fee":450000,"extendedDate":"2026-12-23"}]}
POST /sessions/2/extensions {"extraHours":1} -> 200
{"hours":3,"endTime":"21:00","price":360000,"extensionCount":1,"extensionFee":270000,"fee":270000,"history":[{"id":5,"oldEndTime":"20:00","newEndTime":"21:00","extraHours":1,"fee":270000,"extendedDate":"2026-12-23"}]}
POST /sessions/2/extensions {"extraHours":1} -> 409
{"error":"The session must end by 21:00"}
POST /sessions/3/extensions {"extraHours":1} -> 200
{"hours":4,"endTime":"13:00","price":250000,"extensionCount":2,"extensionFee":750000,"fee":250000,"history":[{"id":3,"oldEndTime":"10:00","newEndTime":"12:00","extraHours":2,"fee":500000,"extendedDate":"2026-12-23"},{"id":6,"oldEndTime":"12:00","newEndTime":"13:00","extraHours":1,"fee":250000,"extendedDate":"2026-12-23"}]}
POST /sessions/3/extensions {"extraHours":1} -> 409
{"error":"Maximum extension limit (2) reached"}
POST /sessions/3/extensions {"extraHours":3} -> 400
{"error":"extraHours must be 1 or 2"}
POST /sessions/3/extensions {"extraHours":"1"} -> 400
{"error":"extraHours must be 1 or 2"}
POST /sessions/19/extensions {"extraHours":1} -> 409
{"error":"The session date has already passed"}
GET /sessions/3/extensions  -> 200
{"history":[{"id":3,"oldEndTime":"10:00","newEndTime":"12:00","extraHours":2,"fee":500000,"extendedDate":"2026-12-23"},{"id":6,"oldEndTime":"12:00","newEndTime":"13:00","extraHours":1,"fee":250000,"extendedDate":"2026-12-23"}]}
GET /sessions/8/extensions  -> 200
{"history":[{"id":4,"oldEndTime":"17:00","newEndTime":"19:00","extraHours":2,"fee":450000,"extendedDate":"2026-12-23"}]}
```

Trên Chrome, mở **Thêm giờ** ở buổi #4. Giờ kết thúc hiện tại là `16:00`. Chọn 2 giờ để xem giờ dự kiến `18:00`. Bấm **Hủy** và xác nhận trong Network rằng không có POST. Mở lại form, chọn 2 giờ, nhấp **Xác nhận** liên tiếp trong khi request đang xử lý. Bảng cập nhật thành 4 giờ, một lần thêm, phí **320.000 VND**. Mở **Xem lịch sử**, tải lại trang và mở lại để đọc bản ghi đã lưu. Kiểm tra thêm lịch sử rỗng của buổi #7 và lỗi vượt hạn mức của buổi #1.

```text
POST /api/sessions/4/extensions → 200 (một yêu cầu)
GET /api/sessions/4/extensions → 200, 200 (trước và sau khi tải lại)
GET /api/sessions/7/extensions → 200 (không có bản ghi chi tiết)
POST /api/sessions/1/extensions → 409 (UI hiện Student weekly hour limit exceeded)
Console: 0 lỗi JavaScript. Có 404 của favicon mặc định và log của phản hồi 409 đã kiểm thử.
npm run build: thành công.
```

Đối chiếu MySQL sau các ca API và Chrome.

```sql
SELECT session_id, TIME_FORMAT(old_end_time, '%H:%i') AS old_end,
       TIME_FORMAT(new_end_time, '%H:%i') AS new_end,
       extra_hours, fee, extended_date
FROM session_extensions
ORDER BY id;
```

```text
session_id	old_end	new_end	extra_hours	fee	extended_date
3	10:00	12:00	2	500000	2026-12-23
8	17:00	19:00	2	450000	2026-12-23
2	20:00	21:00	1	270000	2026-12-23
3	12:00	13:00	1	250000	2026-12-23
4	16:00	18:00	2	320000	2026-12-23
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Hoàn thành buổi, điểm thưởng và báo cáo)

Chạy backend ở `http://localhost:8080`, React ở `http://localhost:5173` và MySQL kiểm thử riêng ở cổng `33397`. Dữ liệu ban đầu lấy từ `init.sql` gốc với `TODAY = 2026-12-23`. Hai buổi bổ sung được tạo riêng để thử hoàn thành đúng trần và bỏ qua trường điểm. Chạy lệnh theo thứ tự vì các ca thành công thay đổi số dư và trạng thái.

```powershell
$api = 'http://localhost:8080/api/sessions'
$mysql = 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe'
$db = @('--no-defaults', '--host=127.0.0.1', '--port=33397', '--protocol=TCP', '--user=root', '--database=tutorhub_db', '--batch', '--skip-column-names')

function Invoke-CompletionEvidence($method, $route, $expectedStatus, $body) {
  if ($body) {
    $lines = $body | curl.exe -sS -X $method -H 'Content-Type: application/json' --data-binary '@-' -w '\n%{http_code}' "$api$route"
  } else {
    $lines = curl.exe -sS -X $method -w '\n%{http_code}' "$api$route"
  }
  if ($LASTEXITCODE -ne 0) { throw "$method $route failed" }
  $status = [int]$lines[-1]
  $response = ($lines[0..($lines.Count - 2)] -join "`n") | ConvertFrom-Json
  "$method $route $body -> $status"
  if ($response.PSObject.Properties['session']) {
    [ordered]@{
      id = $response.session.id
      status = $response.session.status
      price = $response.session.price
      hours = $response.session.hours
      actualHours = $response.session.actualHours
      adjustedTotal = $response.session.adjustedTotal
      pointsUsed = $response.session.pointsUsed
      paidAmount = $response.session.paidAmount
      pointsEarned = $response.session.pointsEarned
      studentPoints = $response.studentPoints
    } | ConvertTo-Json -Compress
  } else {
    $response | ConvertTo-Json -Compress
  }
  if ($status -ne $expectedStatus) { throw "Expected $expectedStatus, received $status" }
}

Invoke-CompletionEvidence GET '/report?from=2026-12-01&to=2026-12-23' 200
Invoke-CompletionEvidence GET '/report?from=2026-12-23&to=2026-12-01' 400
Invoke-CompletionEvidence GET '/report?from=2026-12-01' 400

$exactId = [int](& $mysql @db --execute @'
INSERT INTO sessions(tutor_id, student_id, session_date, start_time, hours, price, status)
SELECT tutor_id, student_id, (SELECT session_date FROM sessions WHERE id=1),
       '08:00:00', 2, 300000, 'CONFIRMED' FROM sessions WHERE id=4;
SELECT LAST_INSERT_ID();
'@)
$zeroId = [int](& $mysql @db --execute @'
INSERT INTO sessions(tutor_id, student_id, session_date, start_time, hours, price, status)
SELECT t.tutor_id, s.student_id, (SELECT session_date FROM sessions WHERE id=10),
       '08:00:00', 1, 250000, 'CONFIRMED'
FROM sessions t JOIN sessions s ON s.id=3 WHERE t.id=4;
SELECT LAST_INSERT_ID();
'@)
"Buoi test dung dung tran: $exactId. Buoi test bo qua diem: $zeroId."

Invoke-CompletionEvidence PATCH "/$zeroId/complete" 200 '{}'
Invoke-CompletionEvidence PATCH '/10/complete' 409 '{"pointsUsed":41}'
Invoke-CompletionEvidence PATCH '/10/complete' 200 '{"pointsUsed":40}'
Invoke-CompletionEvidence PATCH "/$exactId/complete" 409 '{"pointsUsed":91}'
Invoke-CompletionEvidence PATCH "/$exactId/complete" 200 '{"pointsUsed":90}'
Invoke-CompletionEvidence PATCH '/1/complete' 400 '{"pointsUsed":-1}'
Invoke-CompletionEvidence PATCH '/1/complete' 400 '{"pointsUsed":1.5}'
Invoke-CompletionEvidence PATCH '/1/complete' 400 '{"pointsUsed":"1"}'
Invoke-CompletionEvidence PATCH '/6/complete' 409 '{}'
Invoke-CompletionEvidence GET '/1/completion-preview?actualHours=1' 200
```

Kết quả API quan sát được. Phản hồi hoàn thành được rút gọn còn các trường dùng để đối chiếu.

```text
GET /report?from=2026-12-01&to=2026-12-23  -> 200
{"completedCount":6,"cancelledCount":2,"cancellationRate":25,"revenue":2470000}
GET /report?from=2026-12-23&to=2026-12-01  -> 400
{"error":"from must be on or before to"}
GET /report?from=2026-12-01  -> 400
{"error":"to must be a valid YYYY-MM-DD date"}
Buoi test dung dung tran: 101. Buoi test bo qua diem: 102.
PATCH /102/complete {} -> 200
{"id":102,"status":"COMPLETED","price":250000,"hours":1,"actualHours":1,"adjustedTotal":250000,"pointsUsed":0,"paidAmount":250000,"pointsEarned":25,"studentPoints":25}
PATCH /10/complete {"pointsUsed":41} -> 409
{"error":"Not enough student points"}
PATCH /10/complete {"pointsUsed":40} -> 200
{"id":10,"status":"COMPLETED","price":500000,"hours":2,"actualHours":2,"adjustedTotal":500000,"pointsUsed":40,"paidAmount":460000,"pointsEarned":46,"studentPoints":46}
PATCH /101/complete {"pointsUsed":91} -> 409
{"error":"pointsUsed exceeds 30% of the adjusted total"}
PATCH /101/complete {"pointsUsed":90} -> 200
{"id":101,"status":"COMPLETED","price":300000,"hours":2,"actualHours":2,"adjustedTotal":300000,"pointsUsed":90,"paidAmount":210000,"pointsEarned":21,"studentPoints":231}
PATCH /1/complete {"pointsUsed":-1} -> 400
{"error":"pointsUsed must be a non-negative whole number"}
PATCH /1/complete {"pointsUsed":1.5} -> 400
{"error":"pointsUsed must be a non-negative whole number"}
PATCH /1/complete {"pointsUsed":"1"} -> 400
{"error":"pointsUsed must be a non-negative whole number"}
PATCH /6/complete {} -> 409
{"error":"The session date has not arrived"}
GET /1/completion-preview?actualHours=1  -> 200
{"actualHours":1,"adjustedTotal":200000,"studentPoints":120,"maxPoints":60,"pointValue":1000,"rewardThreshold":10000}
```

**Thao tác trên Chrome.** Mở **Hoàn thành** ở buổi #1 rồi đổi số giờ thực học từ 2 xuống 1. Form hiển thị giá ban đầu **400.000 VND**, tiền điều chỉnh **200.000 VND** và tối đa **60 điểm**. Nhập 40 điểm thấy dự kiến giảm **40.000 VND**, thực trả **160.000 VND** và thưởng **16 điểm**. Gửi 61 điểm để kiểm tra lỗi `409`, sau đó đổi về 0 và nhấp **Hoàn thành** liên tiếp. Network ghi nhận một PATCH thành công cho lượt gửi 0 điểm.

Tải lại trang để kiểm tra buổi #1 vẫn đã hoàn thành, có ghi chú rút ngắn và không còn thao tác xác nhận, thêm giờ hoặc hoàn thành. Mở liên kết **Báo cáo buổi học**. Sau bốn lượt hoàn thành ở trên, khoảng `2026-12-01` đến `2026-12-23` hiển thị 10 buổi hoàn thành, 2 buổi hủy, tỷ lệ **17%** và doanh thu **3.590.000 VND**. Kiểm tra tiếp khoảng ngày đảo ngược và khoảng không dữ liệu.

```text
{"browser":"completion preview and official response","patchStatuses":[409,200],"body":{"session":{"id":1,"status":"COMPLETED","price":400000,"hours":2,"actualHours":1,"adjustedTotal":200000,"pointsUsed":0,"paidAmount":200000,"pointsEarned":20},"studentPoints":140}}
{"browser":"reload, completed actions removed, report link, result, error and empty state","reportStatuses":[200,400,200],"javascriptErrors":0}
npm run build: thành công.
```

Đối chiếu MySQL sau các thao tác.

```powershell
$sql = @'
SELECT s.id, s.status, s.hours, s.actual_hours, s.adjusted_total,
       s.points_used, s.paid_amount, s.points_earned, st.points AS student_points
FROM sessions s JOIN students st ON st.id = s.student_id
WHERE s.id IN (1, 10, $exactId, $zeroId)
ORDER BY s.id;
'@
$sql = $sql.Replace('$exactId', [string]$exactId).Replace('$zeroId', [string]$zeroId)
& $mysql @db --column-names --execute $sql
```

```text
id	status	hours	actual_hours	adjusted_total	points_used	paid_amount	points_earned	student_points
1	COMPLETED	2	1	200000	0	200000	20	140
10	COMPLETED	2	2	500000	40	460000	46	46
101	COMPLETED	2	2	300000	90	210000	21	231
102	COMPLETED	1	1	250000	0	250000	25	25
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | | | |
| 2 | | | |
| 3 | | | |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
(Dán kết quả tại đây)
```
