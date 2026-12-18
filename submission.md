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

Ghi các ca: giờ thêm trước 18:00, giờ thêm vắt qua mốc 18:00, buổi dài hơn 3 giờ sau khi thêm, kết thúc đúng 21:00, kết thúc sau 21:00, vượt hạn mức giờ/tuần, thêm giờ lần 3, số giờ thêm sai, buổi đã qua, xem lịch sử.

```shell
(Lệnh hoặc thao tác đã chạy)
```

```text
(Kết quả)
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
