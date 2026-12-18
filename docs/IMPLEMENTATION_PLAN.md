# TutorHub Sessions — Kế hoạch triển khai

Áp dụng [AGENTS.md](../AGENTS.md) và [đặc tả nghiệp vụ](SPECIFICATION.md). Mã FR và AC trong tài liệu này tham chiếu đặc tả. Các mã test tham chiếu [TEST_CASES.md](TEST_CASES.md). Số task trong kế hoạch là thứ tự triển khai, độc lập với cách đánh số mục trong đề.

## Phạm vi và thứ tự

- Các tệp dự kiến ghi dưới đây dùng đường dẫn tương đối. Với Java, `BE` là `tutorhub-sessions/backend/src/main/java/com/tutorhub`, `TEST` là `tutorhub-sessions/backend/src/test/java/com/tutorhub`, và `FE` là `tutorhub-sessions/frontend/src`.
- **Mục 4.1 của đề** gồm Task 2.1–2.3 và phần lọc, xác nhận trên UI của Task 4.4. Làm 2.1 trước 2.2 để bộ lọc dùng cùng thứ tự. Task 2.3 có thể kiểm thử qua API riêng.
- **Mục 4.2** gồm Task 3.1 → 3.2 → 3.3. Task 3.1 kiểm thử quy tắc độc lập bằng Gradle. Task 3.2 mở API ghi khi đã có khả năng lưu lịch sử cùng transaction. Task 3.3 dùng API này qua UI.
- **Mục 4.3** gồm Task 4.1 → 4.2 và Task 4.3 độc lập với quyết toán rút ngắn khi dùng dữ liệu hoàn thành đã có. Task 4.4 ghép UI với các API đã sẵn sàng. Task 4.2 dùng chi tiết phí lưu ở Task 3.2.
- **Mục 4.4–4.5** lần lượt gồm Task 5, 6 và 7. Task 5 có thể đánh giá patch độc lập. Task 6 chạy sau khi tích hợp. Task 7 tổng hợp bằng chứng có thật từ các bước trước.
- Các mục đề xuất hoặc cần đối chiếu vẫn mang trạng thái nêu tại [đặc tả §14.2](SPECIFICATION.md#142-chi-tiết-cần-đối-chiếu-với-bản-đề-đầy-đủ), gồm hợp đồng báo cáo, cách làm tròn phí lẻ và quyết toán rút ngắn cho dữ liệu cũ thiếu chi tiết. Khi chưa xác định được số tiền từ dữ liệu đáng tin cậy, ghi tình trạng của ca vào báo cáo thay vì suy diễn phí hoặc tạo lịch sử.

## Lệnh kiểm chứng chung

Chạy lệnh Git tại repository root trước và sau từng task.

```powershell
git status --short --branch
git diff
git diff --stat
git diff --cached --stat
```

Với tệp mới chưa stage, dùng `git diff --no-index --stat -- NUL <path>` và đọc diff tương ứng. Exit code 1 của `git diff --no-index` nghĩa là có khác biệt. Giữ các thay đổi có sẵn của người dùng.

Chạy backend từ `tutorhub-sessions/backend` với `./gradlew.bat bootRun` và chạy `./gradlew.bat test` khi có kiểm thử backend liên quan. Chạy frontend từ `tutorhub-sessions/frontend` với `npm run dev` hoặc `npm run build`. Trên PowerShell dùng `curl.exe -sS -i '<URL>'` để ghi status và body. Với POST JSON, có thể gửi một tệp payload bằng `curl.exe -sS -i -X POST '<URL>' -H 'Content-Type: application/json' --data-binary '@payload.json'`. Tệp payload tạm nằm ngoài các tệp bàn giao. Các URL rút gọn bên dưới dùng gốc `http://localhost:8080`. Sau thao tác ghi, truy vấn bằng MySQL client với các ID vừa kiểm thử. Dùng cơ sở dữ liệu kiểm thử tách biệt cho ca ghi, reset hoặc tạo lỗi lưu.

Sau mỗi task ghi Expected Result, Actual Result, bằng chứng và vấn đề còn tồn tại. Test chưa chạy mang trạng thái `NOT RUN`. Commit message chỉ là đề xuất. Dừng sau mỗi task để người dùng kiểm tra trước khi commit hoặc nhận việc tiếp theo.

## Task 2.1 — Sửa thứ tự danh sách

- **Mục tiêu** · Chuẩn hóa thứ tự danh sách (FR-03, AC-02).
- **Phạm vi** · Đổi truy vấn sắp xếp hiện có và điểm gọi trong Service. Giữ cấu trúc JSON và lọc trạng thái.
- **File dự kiến thay đổi** · `BE/repository/TutoringSessionRepository.java`, `BE/service/SessionService.java`.
- **Quy tắc nghiệp vụ** · Ngày giảm dần, giờ bắt đầu tăng dần, ID tăng dần khi bằng giờ.
- **Điều kiện hoàn thành** · API và bảng đang dùng API cho cùng thứ tự khi không lọc hoặc lọc trạng thái.
- **Test thành công** · `SORT-01` trên seed gốc, `SORT-02` sau lọc.
- **Test thất bại** · `SORT-03` với trạng thái không hợp lệ để phát hiện hồi quy.
- **Lệnh kiểm chứng** · `curl.exe -sS -i 'http://localhost:8080/api/sessions'`, lặp với `?status=PENDING` và `?status=INVALID`.
- **Expected result** · `200` và các ID ngày `2026-12-23` là `1, 3, 2` trước lọc. Trạng thái sai trả `400` với `error`.
- **Commit message đề xuất** · `fix(sessions): correct session list ordering`.

## Task 2.2 — Lọc theo học viên

- **Mục tiêu** · Cho phép lọc danh sách theo học viên qua API (FR-03, AC-02).
- **Phạm vi** · Xử lý `studentId` tùy chọn, kiểm tra tồn tại và kết hợp với `status`. Điều khiển React thực hiện ở Task 4.4.
- **File dự kiến thay đổi** · `BE/controller/SessionController.java`, `BE/service/SessionService.java`, `BE/repository/TutoringSessionRepository.java` nếu đưa bộ lọc vào truy vấn.
- **Quy tắc nghiệp vụ** · ID là số nguyên dương trong miền `BIGINT`. Kết hợp hai bộ lọc bằng AND và giữ thứ tự Task 2.1.
- **Điều kiện hoàn thành** · Kết quả chỉ có học viên đã chọn, học viên hợp lệ không có buổi nhận mảng rỗng, API cũ vẫn dùng được khi bỏ tham số.
- **Test thành công** · `FILTER-01`–`FILTER-03` gồm lọc riêng, kết hợp và rỗng.
- **Test thất bại** · `FILTER-04`, `FILTER-05` cho ID sai kiểu hoặc không tồn tại.
- **Lệnh kiểm chứng** · `curl.exe -sS -i 'http://localhost:8080/api/sessions?studentId=3&status=PENDING'`, lặp với từng query trong ma trận.
- **Expected result** · `200` với kết quả đúng điều kiện, `400` cho ID sai, `404` cho học viên không tồn tại.
- **Commit message đề xuất** · `feat(sessions): filter sessions by student`.

## Task 2.3 — Xác nhận buổi

- **Mục tiêu** · Thêm API xác nhận và lưu trạng thái (FR-04, AC-03).
- **Phạm vi** · Endpoint và Service xác nhận. Kiểm tra cách đọc `TODAY` từ `.env` qua cấu hình Spring và xử lý fallback ngày cố định nếu còn. Nút xác nhận thực hiện ở Task 4.4.
- **File dự kiến thay đổi** · `BE/controller/SessionController.java`, `BE/service/SessionService.java`, `BE/exception/GlobalExceptionHandler.java` nếu cần chuẩn hóa lỗi ID, `tutorhub-sessions/backend/src/main/resources/application.properties` nếu cần chỉnh nguồn cấu hình.
- **Quy tắc nghiệp vụ** · Chỉ `PENDING` và `sessionDate >= TODAY` được chuyển thành `CONFIRMED`.
- **Điều kiện hoàn thành** · Lưu trạng thái thành công, gọi lặp hoặc ca lỗi không làm thay đổi dữ liệu. Chứng minh nguồn ngày mà không in bí mật.
- **Test thành công** · `CONFIRM-01`, `CONFIRM-02` cho đúng ngày và tương lai.
- **Test thất bại** · `CONFIRM-03`–`CONFIRM-06` cho quá khứ, sai trạng thái, tài nguyên thiếu và ID sai.
- **Lệnh kiểm chứng** · Gọi `GET /api/health` rồi `curl.exe -sS -i -X POST "http://localhost:8080/api/sessions/$sessionId/confirm"`. Truy vấn `sessions.status` trước và sau.
- **Expected result** · `200` và trạng thái `CONFIRMED` đã lưu. Ca lỗi trả `400`, `404` hoặc `409` theo ma trận.
- **Commit message đề xuất** · `feat(sessions): confirm eligible pending bookings`.

## Task 3.1 — Validation và tính phí thêm giờ

- **Mục tiêu** · Xác minh quy tắc thêm giờ trước khi mở luồng ghi (FR-05, AC-04–AC-05).
- **Phạm vi** · Viết quy tắc thuần trong Service hoặc lớp nghiệp vụ cùng package, kiểm thử trực tiếp. Task 3.2 nối quy tắc vào DTO, endpoint và transaction.
- **File dự kiến thay đổi** · `BE/service/SessionService.java` hoặc `BE/service/SessionExtensionRules.java` nếu cần tách, `TEST/service/SessionExtensionRulesTest.java`.
- **Quy tắc nghiệp vụ** · Cho phép `PENDING` hoặc `CONFIRMED` từ `TODAY` thêm 1–2 giờ mỗi lần, tối đa 2 lần. Dùng giờ bắt đầu từng giờ để tính 100% trước `18:00`, 150% từ `18:00`. Kết thúc tối đa `21:00`. Tổng tuần thứ Hai–Chủ nhật loại `CANCELLED` và đếm buổi đang sửa đúng một lần.
- **Điều kiện hoàn thành** · Quy tắc trả phí và giờ mới đúng ở các mốc, từ chối mọi ca sai. Lệnh Gradle phải thực thi các ca đã chọn. Các ca API tương đương được chạy sau Task 3.2.
- **Test thành công** · `EXT-R01`–`EXT-R05`, gồm giờ đúng biên và lần thêm thứ hai.
- **Test thất bại** · `EXT-R06`–`EXT-R08`, gồm sau giờ đóng cửa, quá hạn mức, sai ngày hoặc sai trạng thái.
- **Lệnh kiểm chứng** · Trong backend, chạy `./gradlew.bat test --tests '*SessionExtensionRulesTest'` và đọc kết quả JUnit.
- **Expected result** · Với đơn giá 200.000 VND, một giờ trước hoặc từ `18:00` lần lượt có phí 200.000 hoặc 300.000 VND. Thêm hai giờ từ `17:00` có phí 500.000 VND.
- **Commit message đề xuất** · `feat(sessions): validate and price extension hours`.

## Task 3.2 — Lưu lịch sử thêm giờ trong MySQL

- **Mục tiêu** · Công bố API thêm giờ và chi tiết. Lưu thay đổi cùng lịch sử (FR-05–FR-06, AC-04–AC-05).
- **Phạm vi** · Nối quy tắc 3.1 vào API, kiểm tra kiểu JSON nghiêm ngặt, thêm entity và repository lịch sử. Lưu dữ liệu đủ để quyết toán từng giờ về sau. Xử lý đồng thời ở ranh giới transaction.
- **File dự kiến thay đổi** · `BE/controller/SessionController.java`, `BE/dto/ExtendSessionRequest.java`, `BE/service/SessionService.java`, `BE/model/SessionExtension.java`, `BE/repository/SessionExtensionRepository.java`, `BE/repository/TutoringSessionRepository.java` nếu cần khóa, `TEST/service/SessionExtensionPersistenceTest.java` nếu cần kiểm chứng rollback. Hỗ trợ schema bằng cơ chế khởi tạo của dự án, giữ dữ liệu gốc trong `init.sql`.
- **Quy tắc nghiệp vụ** · Ghi `hours`, `extensionCount`, `extensionFee` và một lịch sử trong cùng transaction. Giữ `price` và trạng thái. Lịch sử mới chứa giờ cũ/mới, số giờ, phí, ngày và chi tiết giá cần cho Task 4.2.
- **Điều kiện hoàn thành** · Lịch sử đọc lại theo thứ tự lần thêm, có thể rỗng đối với bản ghi cũ, dữ liệu còn sau khởi động lại và lỗi ghi rollback toàn bộ.
- **Test thành công** · `EXT-DB01`–`EXT-DB03`.
- **Test thất bại** · `EXT-DB04`–`EXT-DB08`, gồm payload sai, ID không tồn tại, lần ba, cạnh tranh và lỗi ghi lịch sử.
- **Lệnh kiểm chứng** · Gọi `POST /api/sessions/{id}/extend` với JSON `{"extraHours":1}`, rồi `GET /api/sessions/{id}`. Đọc `sessions` và `session_extensions` theo ID trước/sau, chạy Gradle test liên quan nếu có.
- **Expected result** · `200` ghi đúng một lịch sử mỗi lượt thành công, dữ liệu giữ sau khởi động lại. Ca từ chối không ghi phí hoặc lịch sử.
- **Commit message đề xuất** · `feat(sessions): persist extension history atomically`.

## Task 3.3 — Giao diện thêm giờ và lịch sử

- **Mục tiêu** · Cho nhân viên thao tác thêm giờ và xem lịch sử trên React (FR-05–FR-06).
- **Phạm vi** · Gọi API chi tiết và thêm giờ, hiển thị form 1–2 giờ, phí, giờ kết thúc, lịch sử và lỗi.
- **File dự kiến thay đổi** · `FE/App.jsx`, `FE/api/sessionsApi.js`, `FE/styles.css` nếu cần.
- **Quy tắc nghiệp vụ** · Hiện thao tác theo trạng thái và ngày, rồi dùng kết quả API để cập nhật bảng và chi tiết. Backend xác thực điều kiện và tính phí.
- **Điều kiện hoàn thành** · Trình duyệt hiển thị dữ liệu đã lưu, giữ bộ lọc hiện có và giữ dữ liệu form sau lỗi.
- **Test thành công** · `EXT-UI01`, thêm giờ và mở lại lịch sử.
- **Test thất bại** · `EXT-UI02`, yêu cầu xung đột do dữ liệu đã đổi từ cửa sổ khác.
- **Lệnh kiểm chứng** · `npm run dev`, `npm run build` trong frontend. Tại `http://localhost:5173`, thao tác form và đọc Network.
- **Expected result** · Thêm hợp lệ trả `200` và cập nhật giờ, phí, lịch sử. Lỗi `409` hiển thị thông báo và không thêm dòng giả.
- **Commit message đề xuất** · `feat(ui): add extension form and history view`.

## Task 4.1 — Hoàn thành buổi và điểm thưởng

- **Mục tiêu** · Quyết toán buổi học đủ giờ, dùng và cấp điểm qua API (FR-07, AC-06–AC-07).
- **Phạm vi** · Luồng hoàn thành đủ giờ và ghi trạng thái/số dư. Để Task 4.2 mở rộng tính tiền theo `actualHours` mà dùng chung transaction và công thức điểm.
- **File dự kiến thay đổi** · `BE/controller/SessionController.java`, `BE/dto/CompleteSessionRequest.java`, `BE/service/SessionService.java`, `BE/model/TutoringSession.java`, `BE/repository/TutoringSessionRepository.java` và `BE/repository/StudentRepository.java` nếu cần khóa.
- **Quy tắc nghiệp vụ** · Chỉ `CONFIRMED` đến ngày học. Tổng đủ giờ là `price + extensionFee`. Điểm dùng là số nguyên không âm, tối đa bằng số dư và 30% quy đổi sang điểm. Mỗi điểm giảm 1.000 VND. Điểm thưởng là phần nguyên của `paidAmount / 10000`.
- **Điều kiện hoàn thành** · Chuyển trạng thái, lưu thời điểm và tiền điểm, cập nhật số dư cùng transaction. Gọi lại hoặc gửi đồng thời chỉ có một lượt quyết toán thành công.
- **Test thành công** · `COMP-01`–`COMP-03`.
- **Test thất bại** · `COMP-04`–`COMP-09`, gồm vượt trần, quá số dư, sai kiểu, sai ngày/trạng thái và rollback.
- **Lệnh kiểm chứng** · Gọi `POST /api/sessions/{id}/complete` với các JSON trong ma trận. Truy vấn bản ghi `sessions` và `students.points` trước/sau.
- **Expected result** · `200` lưu `COMPLETED`, với số dư mới bằng điểm cũ trừ điểm dùng cộng thưởng. Sai dữ liệu hoặc xung đột không cập nhật điểm.
- **Commit message đề xuất** · `feat(sessions): complete bookings and settle reward points`.

## Task 4.2 — Xử lý buổi học bị rút ngắn

- **Mục tiêu** · Quyết toán theo giờ thực học đã chốt ở đặc tả §14.1 (FR-08, AC-08).
- **Phạm vi** · Mở rộng API hoàn thành, lưu `actual_hours` và `adjusted_total`, tính tiền theo thứ tự giờ từ dữ liệu giá lúc đặt hoặc lúc thêm.
- **File dự kiến thay đổi** · `BE/dto/CompleteSessionRequest.java`, `BE/model/TutoringSession.java`, `BE/service/SessionService.java`, `BE/repository/SessionExtensionRepository.java` nếu cần truy vấn thêm và `BE/model/SessionExtension.java` nếu đặc tả chi tiết giá yêu cầu.
- **Quy tắc nghiệp vụ** · Khi bỏ `actualHours`, dùng `hours`. Khi nhập, chấp nhận số nguyên từ 1 đến `hours`. Giữ `price`, `extensionFee` và `hours`, rồi tính trần điểm trên `adjustedTotal`. Hạn mức tuần tiếp tục dùng giờ đã đăng ký.
- **Điều kiện hoàn thành** · Kết quả đúng cho ca seed #1 và ca có giờ thêm. Tiền và điểm được lưu cùng transaction. API vẫn đọc được bản ghi hoàn thành cũ. Cách xử lý trường hợp dữ liệu phí lịch sử không đủ căn cứ phải được đối chiếu theo §14.2 trước khi chốt ca `SHORT-07`.
- **Test thành công** · `SHORT-01`–`SHORT-04`.
- **Test thất bại** · `SHORT-05`, `SHORT-06` cho giờ sai kiểu, ngoài miền và vượt trần sau điều chỉnh. `SHORT-07` dành cho dữ liệu lịch sử chưa đủ căn cứ.
- **Lệnh kiểm chứng** · Gọi `POST /api/sessions/{id}/complete` với `{"actualHours":1,"pointsUsed":0}` trên ca seed. Đọc lại buổi và SQL các trường `actual_hours`, `adjusted_total`, giờ/giá cũ cùng điểm.
- **Expected result** · Buổi #1 lưu 1 giờ, `adjustedTotal = 200000`, `paidAmount = 200000`, `pointsEarned = 20`. Ca hợp lệ khác dùng đúng các giờ đầu theo lịch.
- **Commit message đề xuất** · `feat(sessions): settle shortened sessions by actual hours`.

## Task 4.3 — Báo cáo

- **Mục tiêu** · Tạo API thống kê khoảng ngày (FR-09, AC-09).
- **Phạm vi** · Tách HTTP, tổng hợp nghiệp vụ và truy vấn từ MySQL. Dùng hợp đồng đề xuất của đặc tả §4.5, §9, §14.2 làm cơ sở đối chiếu trước khi chốt. UI ở 4.4.
- **File dự kiến thay đổi** · `BE/controller/ReportController.java`, `BE/service/ReportService.java`, `BE/dto/SessionReportResponse.java`, `BE/repository/TutoringSessionRepository.java`.
- **Quy tắc nghiệp vụ** · Nhận hai ngày hợp lệ với `from <= to` và tính cả hai đầu mút. Theo đề xuất dùng `sessionDate`, chỉ cộng `paidAmount` của buổi hoàn thành, kỳ rỗng toàn 0, tỷ lệ hủy 0,5 làm tròn lên.
- **Điều kiện hoàn thành** · Số tổng và theo trạng thái khớp SQL trên cùng tập ngày, tỷ lệ đúng quy tắc, không chia cho 0.
- **Test thành công** · `REPORT-01`–`REPORT-04`.
- **Test thất bại** · `REPORT-05`–`REPORT-07` với thiếu tham số, ngày sai, đảo khoảng.
- **Lệnh kiểm chứng** · `curl.exe -sS -i 'http://localhost:8080/api/reports/sessions?from=2026-12-19&to=2026-12-23'` và truy vấn MySQL theo cùng khoảng.
- **Expected result** · `200` với kết quả gồm hai đầu mút hoặc chỉ số 0 khi rỗng. `12,5%` trả `13` theo đề xuất. Tham số sai trả `400`.
- **Commit message đề xuất** · `feat(reports): summarize sessions over a date range`.

## Task 4.4 — Tích hợp giao diện

- **Mục tiêu** · Tích hợp bộ lọc học viên, xác nhận, hoàn thành, giờ thực học, báo cáo và giữ được luồng đặt buổi (FR-01–FR-04, FR-07–FR-09).
- **Phạm vi** · Kết nối các API, bỏ ID và ngày mặc định gán cứng trong form đặt buổi, tái sử dụng phần thêm giờ từ 3.3.
- **File dự kiến thay đổi** · `FE/App.jsx`, `FE/api/sessionsApi.js`, `FE/styles.css` nếu cần.
- **Quy tắc nghiệp vụ** · Hiện thao tác theo điều kiện trong đặc tả và giữ bộ lọc sau khi tải lại. Bỏ `actualHours` khỏi JSON khi để trống và gửi 0 khi không dùng điểm.
- **Điều kiện hoàn thành** · Luồng đặt → xác nhận → hoàn thành trên buổi hợp lệ theo ngày, bộ lọc kết hợp, báo cáo rỗng và hiển thị lỗi đều kiểm tra được qua trình duyệt.
- **Test thành công** · `UI-01`–`UI-03`.
- **Test thất bại** · `UI-04`, `UI-05` với điểm vượt số dư và báo cáo sai khoảng.
- **Lệnh kiểm chứng** · `npm run build` và `npm run dev`, thao tác qua `http://localhost:5173`, đối chiếu Network và API.
- **Expected result** · Bảng và form lấy dữ liệu thật từ API, gồm trạng thái, tiền, điểm và báo cáo. Form giữ dữ liệu cần sửa sau lỗi.
- **Commit message đề xuất** · `feat(ui): integrate confirmation completion and reporting`.

## Task 5 — Phản biện sample-agent.diff

- **Mục tiêu** · Ghi đúng ba lỗi của patch theo mục 4.4 của đề.
- **Phạm vi** · Mỗi lỗi trích đúng đoạn, chỉ ra hậu quả bằng đầu vào hoặc dữ liệu cụ thể và nêu cách sửa. Đọc patch tại chỗ. Nếu cần tái hiện, dùng kiểm tra cô lập hoặc môi trường kiểm thử riêng.
- **File dự kiến thay đổi** · Bảng mục 5 của `submission.md`.
- **Quy tắc nghiệp vụ** · Dùng đặc tả làm mốc đối chiếu. Ghi rõ ví dụ phân tích và bằng chứng chạy thật nếu có.
- **Điều kiện hoàn thành** · Ba lỗi có hậu quả phân biệt, dẫn đúng dòng patch và có cách sửa kiểm chứng được. `sample-agent.diff` giữ nguyên.
- **Test thành công** · `REVIEW-01`, đối chiếu đủ ba mục có căn cứ.
- **Test thất bại** · `REVIEW-02`, kiểm tra phát hiện mục trùng, thiếu hậu quả hoặc thay đổi patch.
- **Lệnh kiểm chứng** · `git diff HEAD -- sample-agent.diff`, `git diff -- submission.md` rồi đối chiếu từng nhận xét với đặc tả và dòng mã.
- **Expected result** · Đúng ba dòng điền đủ, diff của patch trống.
- **Commit message đề xuất** · `docs: record three sample agent patch findings`.

## Task 6 — Regression testing và build

- **Mục tiêu** · Xác nhận tính tương thích của các luồng từ starter-kit đến tính năng mới (AC-01–AC-10).
- **Phạm vi** · Chạy lại ma trận API, UI và MySQL. Kiểm tra khởi tạo từ seed gốc và luồng nghiệp vụ trên bộ dữ liệu khác cùng cấu trúc. Điều tra và ghi lỗi thực tế.
- **File dự kiến thay đổi** · `docs/TEST_CASES.md` để ghi kết quả và bằng chứng. Sửa lỗi nghiệp vụ thuộc task tương ứng khi được giao.
- **Quy tắc nghiệp vụ** · Bảo toàn đặt buổi, ngày từ cấu hình, dữ liệu gốc và hợp đồng lỗi. Test phát hiện lỗi hoặc bị chặn phải ghi đúng kết quả.
- **Điều kiện hoàn thành** · Có kết quả Gradle, build Vite, ca trực tiếp trên API/đọc DB và giao diện. Các ca chưa chạy có lý do trong báo cáo.
- **Test thành công** · `REG-01`, `REG-02`, `REG-05`–`REG-08` và các ca tính năng hợp lệ đã liệt kê.
- **Test thất bại** · `REG-03`, `REG-04` và các ca API từ chối trong ma trận.
- **Lệnh kiểm chứng** · `./gradlew.bat test`, `npm run build`, các lệnh API từ từng task và truy vấn SQL đối sánh. Chỉ khởi tạo `init.sql` trong MySQL kiểm thử được phép reset.
- **Expected result** · Build thành công, luồng đặt buổi hoạt động trên hai nguồn dữ liệu, các ca lỗi trả đúng status. Báo cáo nêu số ca thực thi thực tế.
- **Commit message đề xuất** · `docs: record TutorHub regression and build evidence`.

## Task 7 — Hoàn thiện submission.md và Git

- **Mục tiêu** · Hoàn thiện phiếu nộp và bằng chứng Git theo mục 4.5 của đề.
- **Phạm vi** · Dẫn liên kết quy ước, đặc tả, kế hoạch, ma trận test và quyết định §14.1. Tổng hợp kết quả chạy thật, phản biện, build và phạm vi Git.
- **File dự kiến thay đổi** · `submission.md`.
- **Quy tắc nghiệp vụ** · Giữ thông tin người dùng đã điền. Bằng chứng có thể đối chiếu và không chứa bí mật. Chỉ commit sau xác nhận của người dùng.
- **Điều kiện hoàn thành** · Các mục phiếu đủ dữ kiện, không có tệp generated hoặc bí mật trong thay đổi chuẩn bị bàn giao, HEAD và phạm vi được báo cáo chính xác.
- **Test thành công** · `SUBMIT-01`, đối chiếu các liên kết, trường bằng chứng và kết quả Git.
- **Test thất bại** · `SUBMIT-02`, rà ca thiếu bằng chứng hoặc có dữ liệu bị cấm. Chặn bàn giao thiếu bằng chứng và ghi rõ phần còn thiếu.
- **Lệnh kiểm chứng** · `git log --oneline`, `git diff --stat a875602 HEAD`, `git diff --stat`, `git diff --cached --stat`, `git status --short`, `git check-ignore -v tutorhub-sessions/.env tutorhub-sessions/backend/build/ tutorhub-sessions/backend/.gradle/ tutorhub-sessions/frontend/node_modules/ tutorhub-sessions/frontend/dist/`. Ghi riêng diff đang chờ review nếu chưa commit.
- **Expected result** · Phiếu dẫn đúng tài liệu, các kết quả khớp bằng chứng, phạm vi Git phân biệt rõ thay đổi đã commit và thay đổi đang chờ.
- **Commit message đề xuất** · `docs: finalize TutorHub submission`.
