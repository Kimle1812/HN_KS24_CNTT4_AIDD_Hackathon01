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

Ghi các ca: hoàn thành không dùng điểm, dùng điểm, dùng đúng mức tối đa, dùng quá 30%, dùng quá số điểm đang có, số điểm sai, buổi chưa tới ngày, buổi rút ngắn do gia sư (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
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
