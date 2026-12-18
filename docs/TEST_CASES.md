# TutorHub Sessions — Ma trận kiểm thử

Các ca bám theo [đặc tả](SPECIFICATION.md) và [kế hoạch](IMPLEMENTATION_PLAN.md). `N/A` trong cột HTTP dùng cho phép thử quy tắc, build, rà tài liệu hoặc thao tác bị chặn ở trình duyệt. `NOT RUN` nghĩa là chưa có kết quả hay bằng chứng. Khi chạy, ghi quan sát của từng lượt, đường dẫn bằng chứng hoặc lệnh tái hiện, rồi cập nhật Status theo kết quả thật.

## Chuẩn bị môi trường

- Chạy MySQL kiểm thử và backend từ `tutorhub-sessions/backend`. Chạy Vite với các ca UI. Đối chiếu `TODAY` bằng nguồn `TUTORHUB_TODAY` trong `.env` cùng API health. Giá trị bài thi là `2026-12-23`.
- Ca ghi cần dữ liệu xuất phát độc lập hoặc được khôi phục trước mỗi lượt. ID seed chỉ dùng đối chiếu. Thay `{id}`, `{studentId}` và `{missingId}` bằng giá trị đã kiểm tra từ MySQL hoặc API. Tạo bản ghi bổ sung trong MySQL kiểm thử, giữ nguyên `init.sql`.
- `POST extend`, `POST confirm` và `POST complete` dùng `/api/sessions/{id}/extend`, `/api/sessions/{id}/confirm` và `/api/sessions/{id}/complete`. Ca báo cáo dùng `GET /api/reports/sessions` theo đặc tả đề xuất. Ca rollback dùng MySQL cô lập với lỗi ghi có thể tái tạo.
- Đối chiếu JSON `{"error":"..."}` cho lỗi API. Giữ status/body, kết quả SQL hoặc Network đã bỏ thông tin nhạy cảm. SHORT-07 chờ quyết định về giá lịch sử ở đặc tả §14.2.

## Danh sách, lọc và xác nhận

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| SORT-01 | FR-03 / AC-02 | Seed gốc. | GET /api/sessions, xét ngày 2026-12-23. | 200 | Ngày giảm dần. Trong ngày đã chọn, ID theo thứ tự 1, 3, 2. | NOT RUN | NOT RUN | NOT RUN |
| SORT-02 | FR-03 / AC-02 | Seed gốc. | GET /api/sessions?status=PENDING. | 200 | Chỉ có PENDING, ngày giảm dần, giờ và ID tăng dần khi trùng các khóa trước. | NOT RUN | NOT RUN | NOT RUN |
| SORT-03 | FR-03 / AC-02 | Backend đang chạy. | GET /api/sessions?status=INVALID. | 400 | JSON có error. | NOT RUN | NOT RUN | NOT RUN |
| FILTER-01 | FR-03 / AC-02 | Seed gốc có học viên 3. | GET /api/sessions?studentId=3. | 200 | Chỉ có học viên 3 và giữ thứ tự SORT-01. | NOT RUN | NOT RUN | NOT RUN |
| FILTER-02 | FR-03 / AC-02 | Học viên 3 có buổi PENDING. | GET /api/sessions?studentId=3&status=PENDING. | 200 | Mọi buổi thỏa cả hai bộ lọc. | NOT RUN | NOT RUN | NOT RUN |
| FILTER-03 | FR-03 / AC-02 | Học viên tồn tại, không có buổi khớp trạng thái. | Gửi studentId và status tương ứng. | 200 | Trả {"sessions":[]}. | NOT RUN | NOT RUN | NOT RUN |
| FILTER-04 | FR-03 / AC-02 | Backend đang chạy. | Thử từng studentId abc, 1.5, 0, -1, 9223372036854775808. | 400 | Mỗi lần trả error về ID. | NOT RUN | NOT RUN | NOT RUN |
| FILTER-05 | FR-03 / AC-02 | ID hợp lệ chưa tồn tại. | GET /api/sessions?studentId={missingId}. | 404 | JSON có error về học viên. | NOT RUN | NOT RUN | NOT RUN |
| CONFIRM-01 | FR-04 / AC-03 | Buổi PENDING đúng TODAY. | POST /api/sessions/{id}/confirm. | 200 | Response và MySQL đều là CONFIRMED. | NOT RUN | NOT RUN | NOT RUN |
| CONFIRM-02 | FR-04 / AC-03 | Buổi PENDING sau TODAY. | POST confirm. | 200 | Buổi chuyển CONFIRMED. | NOT RUN | NOT RUN | NOT RUN |
| CONFIRM-03 | FR-04 / AC-03 | Buổi PENDING trước TODAY. | POST confirm. | 409 | Trạng thái vẫn PENDING. | NOT RUN | NOT RUN | NOT RUN |
| CONFIRM-04 | FR-04 / AC-03 | Có buổi CONFIRMED, COMPLETED, CANCELLED. | Gọi confirm từng buổi, gồm gọi lại buổi mới xác nhận. | 409 | Từng trạng thái giữ nguyên. | NOT RUN | NOT RUN | NOT RUN |
| CONFIRM-05 | FR-04 / AC-03 | ID dương chưa tồn tại. | POST /api/sessions/{missingId}/confirm. | 404 | JSON có error về buổi. | NOT RUN | NOT RUN | NOT RUN |
| CONFIRM-06 | FR-04 / AC-03 | Backend đang chạy. | POST /api/sessions/abc/confirm. | 400 | JSON có error về ID. | NOT RUN | NOT RUN | NOT RUN |

## Thêm giờ — kiểm thử quy tắc

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| EXT-R01 | FR-05 / AC-04 | Buổi hợp lệ, giá giờ 200000 VND. | Thêm 1 giờ từ 16:00. | N/A | Kết thúc 17:00, phí 200000. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R02 | FR-05 / AC-04 | Buổi hợp lệ, giá giờ 200000 VND. | Thêm 1 giờ từ 18:00. | N/A | Kết thúc 19:00, phí 300000. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R03 | FR-05 / AC-04 | Buổi hợp lệ, giá giờ 200000 VND. | Thêm 2 giờ từ 17:00. | N/A | Kết thúc 19:00, phí 500000. Tính 100% cho 17:00 và 150% cho 18:00. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R04 | FR-05 / AC-04 | Buổi 3 giờ, kết thúc 19:00, tuần còn chỗ. | Thêm 2 giờ. | N/A | Kết thúc đúng 21:00, tổng 5 giờ. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R05 | FR-05 / AC-05 | Đã thêm lần đầu. Có buổi CANCELLED và buổi ở tuần khác sát Chủ nhật/thứ Hai. | Thêm 1 giờ sao cho tổng của tuần mục tiêu đúng hạn mức. | N/A | Cho phép lần hai. Loại CANCELLED và buổi ngoài tuần, đếm buổi đang xét đúng một lần. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R06 | FR-05 / AC-04 | Buổi kết thúc 20:00. | Thêm 2 giờ. | N/A | Từ chối kết thúc sau 21:00. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R07 | FR-05 / AC-05 | Tổng tuần chưa hủy đã bằng hạn mức. | Thêm 1 giờ. | N/A | Từ chối do vượt hạn mức. | NOT RUN | NOT RUN | NOT RUN |
| EXT-R08 | FR-05 / AC-05 | Có buổi quá khứ, buổi sai trạng thái và buổi đã thêm hai lần. | Thử thêm 1 giờ cho từng buổi, sau đó thử 0 và 3 giờ trên buổi hợp lệ. | N/A | Từ chối theo ngày, trạng thái, số lần hoặc số giờ đầu vào. | NOT RUN | NOT RUN | NOT RUN |

## Thêm giờ — API, MySQL và UI

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| EXT-DB01 | FR-05–FR-06 / AC-04 | Các buổi đúng hoặc sau TODAY, giá giờ 200000 VND, đủ hạn mức và kết thúc lần lượt 16:00, 18:00, 17:00, 19:00. | POST extend với extraHours lần lượt 1, 1, 2, 2. | 200 | Phí lần lượt 200000, 300000, 500000, 600000. Ca cuối kết thúc 21:00. Mỗi lượt tăng count một và ghi một lịch sử. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB02 | FR-05–FR-06 / AC-05 | Buổi PENDING hoặc CONFIRMED đủ điều kiện, đã thêm lần đầu. | POST extend lần hai, GET chi tiết trước và sau khởi động lại. | 200 | Lưu lần hai, giữ status và price. Lịch sử đúng thứ tự và tồn tại sau khởi động lại. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB03 | FR-06 / AC-10 | Buổi cũ có tổng phí nhưng thiếu lịch sử. | GET /api/sessions/{id}. | 200 | Giữ tổng đã lưu, history chỉ chứa bản ghi có thật. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB04 | FR-05 / AC-05 | Buổi hợp lệ. | Gửi riêng {}, extraHours null, 0, 3, 1.5, và chuỗi "1". | 400 | Mỗi request trả error, giữ nguyên buổi và lịch sử. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB05 | FR-05 / AC-05 | ID buổi hợp lệ chưa tồn tại. | POST extend với {"extraHours":1}. | 404 | Trả error, không ghi lịch sử. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB06 | FR-05 / AC-04–AC-05 | Có buổi trước TODAY, sai trạng thái, đã thêm hai lần, vượt tuần và buổi còn hạn mức kết thúc 20:00. | Thêm 1 giờ cho từng buổi đầu, thêm 2 giờ cho buổi kết thúc 20:00. | 409 | Giờ, phí, số lần và lịch sử giữ nguyên. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB07 | FR-05–FR-06 / AC-05 | Buổi còn một lượt, mỗi request hợp lệ nếu gửi riêng. | Gửi hai request POST extend đồng thời. | 200 và 409 | Chỉ một lượt được lưu và có đúng một lịch sử mới. | NOT RUN | NOT RUN | NOT RUN |
| EXT-DB08 | FR-05–FR-06 / AC-05 | MySQL kiểm thử có thể tái tạo lỗi lưu lịch sử sau bước cập nhật buổi. | POST extend hợp lệ, truy vấn hai bảng. | 5xx | Rollback giờ, phí, count và lịch sử. | NOT RUN | NOT RUN | NOT RUN |
| EXT-UI01 | FR-05–FR-06 | Vite, backend và MySQL chạy, buổi hợp lệ. | Thêm 1 giờ trên UI, mở lại chi tiết. | 200 | Bảng và chi tiết khớp giờ, phí và lịch sử đã lưu. | NOT RUN | NOT RUN | NOT RUN |
| EXT-UI02 | FR-05–FR-06 | Form đã mở, phiên khác đã dùng lượt cuối. | Gửi form đang mở. | 409 | Banner hiển thị error, không hiện lượt thêm thành công. | NOT RUN | NOT RUN | NOT RUN |

## Hoàn thành và điểm thưởng

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| COMP-01 | FR-07 / AC-06 | Buổi CONFIRMED đúng TODAY, tổng 400000, số dư P. | POST complete với {"pointsUsed":0}. | 200 | COMPLETED, completedDate là TODAY, paidAmount 400000, thưởng 40, số dư P + 40. | NOT RUN | NOT RUN | NOT RUN |
| COMP-02 | FR-07 / AC-06 | Buổi CONFIRMED trước TODAY, tổng 400000, số dư 150. | POST complete với {"pointsUsed":50}. | 200 | paidAmount 350000, thưởng 35, số dư 135. | NOT RUN | NOT RUN | NOT RUN |
| COMP-03 | FR-07 / AC-06 | Buổi CONFIRMED đến ngày, tổng 400000, số dư 150. | POST complete với {"pointsUsed":120}. | 200 | Dùng đúng 30%, paidAmount 280000, thưởng 28, số dư 58. | NOT RUN | NOT RUN | NOT RUN |
| COMP-04 | FR-07 / AC-07 | Buổi CONFIRMED đến ngày, tổng 400000, số dư 150. | POST complete với {"pointsUsed":121}. | 409 | Vượt trần 30%, trạng thái và số dư không đổi. | NOT RUN | NOT RUN | NOT RUN |
| COMP-05 | FR-07 / AC-07 | Buổi CONFIRMED đến ngày, tổng 400000, số dư 40. | POST complete với {"pointsUsed":41}. | 409 | Vượt số dư dù trong trần 30%. | NOT RUN | NOT RUN | NOT RUN |
| COMP-06 | FR-07 / AC-07 | Buổi CONFIRMED đến ngày. | Gửi riêng {}, pointsUsed null, -1, 1.0, 1.5, "0", true và số vượt kiểu. | 400 | Mỗi lần trả error, buổi và điểm giữ nguyên. | NOT RUN | NOT RUN | NOT RUN |
| COMP-07 | FR-07 / AC-07 | Có buổi CONFIRMED tương lai, PENDING đến ngày và CANCELLED. | Gọi complete với 0 điểm cho từng buổi. | 409 | Từng lần bị từ chối, không đổi điểm. | NOT RUN | NOT RUN | NOT RUN |
| COMP-08 | FR-07 / AC-06 | Buổi CONFIRMED đến ngày, đủ điểm. | Gửi hai request complete đồng thời rồi gọi lại sau khi hoàn thành. | 200 và 409 | Một lượt thành công, các lượt còn lại trả 409. Số dư chỉ cập nhật một lần. | NOT RUN | NOT RUN | NOT RUN |
| COMP-09 | FR-07 / AC-06 | MySQL kiểm thử tái tạo được lỗi lần ghi thứ hai trong transaction. | POST complete hợp lệ, đọc lại sessions và students. | 5xx | Cả hai bản ghi giữ trạng thái ban đầu. | NOT RUN | NOT RUN | NOT RUN |

## Buổi học bị rút ngắn

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| SHORT-01 | FR-08 / AC-08 | Seed gốc: buổi #1 CONFIRMED đúng TODAY, 2 giờ giá 400000. | POST complete với {"actualHours":1,"pointsUsed":0}. | 200 | actualHours 1, adjustedTotal 200000, paidAmount 200000, điểm thưởng 20. Giờ và giá gốc giữ nguyên. | NOT RUN | NOT RUN | NOT RUN |
| SHORT-02 | FR-08 / AC-08 | Buổi CONFIRMED đến ngày, giá đặt 200000, phí thêm 500000, lịch sử đủ. | POST complete bỏ actualHours và gửi pointsUsed 0. | 200 | actualHours bằng hours, adjustedTotal và paidAmount bằng 700000. | NOT RUN | NOT RUN | NOT RUN |
| SHORT-03 | FR-08 / AC-08 | Buổi đặt 1 giờ lúc 16:00 giá 200000, thêm 2 giờ từ 17:00, đến ngày học. | POST complete với {"actualHours":2,"pointsUsed":0}. | 200 | Tính giờ đặt và giờ thêm 17:00. adjustedTotal và paidAmount bằng 400000, thưởng 40. hours vẫn 3, extensionFee vẫn 500000. | NOT RUN | NOT RUN | NOT RUN |
| SHORT-04 | FR-08 / AC-05 | Buổi học 1 trong 3 giờ đăng ký đã hoàn thành, học viên còn đúng 1 giờ tuần theo hours. | Đặt hoặc thêm 1 giờ hợp lệ cùng tuần. | 201 khi đặt, 200 khi thêm | Tổng bằng hạn mức và vẫn tính 3 giờ cho buổi đã rút ngắn. | NOT RUN | NOT RUN | NOT RUN |
| SHORT-05 | FR-08 / AC-08 | Buổi CONFIRMED đến ngày, đăng ký 2 giờ. | Gửi riêng actualHours 0, -1, 3, 1.5, "1", null với pointsUsed 0. | 400 | Trả error mỗi lượt, không đổi buổi hoặc điểm. | NOT RUN | NOT RUN | NOT RUN |
| SHORT-06 | FR-08 / AC-07–AC-08 | Buổi 2 giờ tổng 400000, rút còn 1 giờ thì adjustedTotal 200000, số dư ít nhất 61. | POST complete với {"actualHours":1,"pointsUsed":61}. | 409 | Trần theo số tiền điều chỉnh là 60, không quyết toán. | NOT RUN | NOT RUN | NOT RUN |
| SHORT-07 | Đặc tả §14.2 | Buổi cũ thiếu căn cứ xác định giá từng giờ sau rút ngắn. | Thử quyết toán theo phương án được chốt. | Chờ đặc tả | Không tạo giá hoặc lịch sử suy diễn. Mã HTTP chờ quyết định. | NOT RUN | NOT RUN | NOT RUN |

## Báo cáo

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| REPORT-01 | FR-09 / AC-09 | Có buổi đúng from, đúng to, ngoài kỳ, và COMPLETED có completedDate lệch sessionDate. | GET báo cáo với from nhỏ hơn to, đối chiếu SQL. | 200 | Tính cả hai đầu theo sessionDate và doanh thu từ paidAmount của COMPLETED theo hợp đồng đề xuất. | NOT RUN | NOT RUN | NOT RUN |
| REPORT-02 | FR-09 / AC-09 | Có buổi trong ngày và hai ngày liền kề. | GET báo cáo với from = to. | 200 | Chỉ tính buổi của ngày đó. | NOT RUN | NOT RUN | NOT RUN |
| REPORT-03 | FR-09 / AC-09 | Khoảng ngày không có buổi. | GET báo cáo kỳ rỗng. | 200 | Đủ chỉ số, tất cả bằng 0. | NOT RUN | NOT RUN | NOT RUN |
| REPORT-04 | FR-09 / AC-09 | Kỳ kiểm thử có 8 buổi, gồm 1 CANCELLED. | GET báo cáo kỳ đó. | 200 | cancellationRate = 13 từ 12,5% theo quy tắc đề xuất. | NOT RUN | NOT RUN | NOT RUN |
| REPORT-05 | FR-09 / AC-09 | API đang chạy. | Bỏ from và bỏ to trong hai lượt riêng. | 400 | Trả error về tham số thiếu. | NOT RUN | NOT RUN | NOT RUN |
| REPORT-06 | FR-09 / AC-09 | API đang chạy. | Gửi from=2026-02-30 hoặc to=23-12-2026. | 400 | Trả error về ngày. | NOT RUN | NOT RUN | NOT RUN |
| REPORT-07 | FR-09 / AC-09 | API đang chạy. | Gửi from=2026-12-24 và to=2026-12-23. | 400 | Trả error về thứ tự ngày. | NOT RUN | NOT RUN | NOT RUN |

## Tích hợp UI

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| UI-01 | FR-01–FR-03 / AC-01–AC-02 | Có MySQL với ID khác seed. | Mở app, chọn gia sư và học viên từ API, đặt buổi rồi lọc kết hợp. | 201 và 200 | Không phụ thuộc ID seed. Buổi mới hiện đúng bộ lọc. | NOT RUN | NOT RUN | NOT RUN |
| UI-02 | FR-04, FR-07–FR-08 | Có buổi PENDING đúng TODAY. | Xác nhận rồi hoàn thành. Để trống giờ thực học, dùng 0 điểm. | 200 | Payload bỏ actualHours. Bảng chuyển CONFIRMED rồi COMPLETED, số tiền khớp API. | NOT RUN | NOT RUN | NOT RUN |
| UI-03 | FR-09 / AC-09 | Có một kỳ có dữ liệu và một kỳ rỗng. | Gửi lần lượt hai kỳ từ UI. | 200 | UI hiển thị số liệu tương ứng, gồm toàn 0 cho kỳ rỗng. | NOT RUN | NOT RUN | NOT RUN |
| UI-04 | FR-07 / AC-07 | Form còn mở nhưng số dư thay đổi ở phiên khác. | Gửi số điểm vượt số dư mới và chưa vượt 30%. | 409 | Hiện error, giữ dữ liệu nhập và không báo hoàn thành. | NOT RUN | NOT RUN | NOT RUN |
| UI-05 | FR-09 / AC-09 | Form báo cáo đang mở. | Nhập from sau to. | N/A nếu UI chặn, 400 nếu gửi | Hiện lỗi ở form hoặc hiển thị error của API. | NOT RUN | NOT RUN | NOT RUN |

## Phản biện, hồi quy và bàn giao

| Test ID | Requirement | Preconditions | Input | Expected HTTP Status | Expected Result | Actual Result | Evidence | Status |
|---|---|---|---|---|---|---|---|---|
| REVIEW-01 | Đề 4.4 | Bản phản biện và patch gốc sẵn sàng. | Đối chiếu từng dòng bảng với patch và đặc tả. | N/A | Đúng 3 lỗi riêng, mỗi lỗi có đoạn mã, hậu quả và cách sửa. | NOT RUN | NOT RUN | NOT RUN |
| REVIEW-02 | Đề 4.4 / AGENTS #13 | Có bảng để rà và bản patch gốc trong Git. | Rà lỗi trùng, thiếu căn cứ và kiểm tra git diff HEAD -- sample-agent.diff. | N/A | Mục trùng hoặc thiếu căn cứ bị phát hiện khi review. Patch không có diff. | NOT RUN | NOT RUN | NOT RUN |
| REG-01 | FR-01–FR-02 / AC-01 | TODAY từ .env, hai cặp gia sư và học viên rảnh. | GET health, tutors, students, sau đó đặt buổi đúng TODAY và sau TODAY. | 200 và 201 | Ngày và danh sách đúng nguồn. Buổi PENDING được lưu với giá bằng hours nhân hourlyRate. | NOT RUN | NOT RUN | NOT RUN |
| REG-02 | FR-02 / AC-01 | Có buổi CANCELLED của cùng gia sư/học viên trong ngày. Tuần vừa đủ nếu bỏ buổi hủy. | Đặt buổi kết thúc đúng 21:00. | 201 | CANCELLED không chặn đặt và không tính vào tuần. | NOT RUN | NOT RUN | NOT RUN |
| REG-03 | FR-02 / AC-01 | Có buổi chưa hủy cùng ngày và học viên khác đã chạm hạn mức. | Thử trùng gia sư, trùng học viên và vượt hạn mức trên ba lượt. | 409 | Đều có error và không có dòng mới. | NOT RUN | NOT RUN | NOT RUN |
| REG-04 | FR-02 / AC-01 | Có gia sư, học viên rảnh. | Thử ngày quá khứ, ngày lịch sai, giờ không tròn, hơn 3 giờ và kết thúc sau 21:00. | 400 | Đều có error và không có dòng mới. | NOT RUN | NOT RUN | NOT RUN |
| REG-05 | AC-10 | MySQL cô lập được phép reset. | Nạp init.sql gốc, khởi động backend, thử đọc và ghi hợp lệ. | 200 và 201 | Schema bổ sung tương thích seed, đọc được dữ liệu cũ và ghi được buổi mới. | NOT RUN | NOT RUN | NOT RUN |
| REG-06 | AC-10 | MySQL có bộ dữ liệu khác cùng cấu trúc và ID/đơn giá khác. | Chạy đặt, lọc, thêm giờ và hoàn thành với các buổi đủ điều kiện. | 201 và 200 | Kết quả dùng đúng dữ liệu khác seed. | NOT RUN | NOT RUN | NOT RUN |
| REG-07 | Đề 4.5 / AGENTS #18 | Gradle Wrapper và frontend dependencies sẵn sàng. | Chạy ./gradlew.bat test và npm run build ở thư mục tương ứng. | N/A | Hai lệnh thành công. Ghi cả số test thực thi và kết quả build. | NOT RUN | NOT RUN | NOT RUN |
| REG-08 | AGENTS #11 | Chạy từ backend/ với .env bài thi. | Đối chiếu nguồn TUTORHUB_TODAY của tiến trình và gọi GET /api/health. | 200 | Nguồn là cấu hình .env và today = 2026-12-23. | NOT RUN | NOT RUN | NOT RUN |
| SUBMIT-01 | Đề 4.5 / AGENTS #18–#20 | Có bằng chứng từ các ca đã chạy. | Mở liên kết trong phiếu, đối chiếu output API, build, git log, diff và status. | N/A | Liên kết đúng, số liệu khớp và phạm vi Git chính xác. | NOT RUN | NOT RUN | NOT RUN |
| SUBMIT-02 | Đề 4.5 / AGENTS #17–#20 | Có bản rà phiếu và danh sách thay đổi. | Rà dấu giữ chỗ, kết quả chưa chạy, bí mật, generated và commit chưa duyệt. | N/A | Phát hiện các mục thiếu hoặc bị cấm để xử lý trước bàn giao. | NOT RUN | NOT RUN | NOT RUN |

## Kết quả hồi quy ngày 2026-12-18

Đã chạy lại trên backend thật, Vite và Chrome headless với MySQL kiểm thử riêng. Khởi đầu có 22 buổi từ seed gốc và `TODAY = 2026-12-23`. Lượt này có **40 kiểm tra API/SQL đạt, 4 không đạt và 4 kịch bản trình duyệt đạt**. Bảng trên tiếp tục mô tả ma trận nghiệm thu, còn bảng dưới ghi đúng phạm vi chạy của lượt này.

| Phạm vi đã chạy | Kết quả thực tế |
|---|---|
| Danh sách, sắp xếp và lọc | Thu đủ 22 buổi theo đúng thứ tự. Ngày 2026-12-23 có ID 1, 3, 2. Lọc cả bốn trạng thái giữ thứ tự. Học viên 1 kết hợp `CONFIRMED` trả 5, 1. Học viên có thật chưa có buổi trả `200` và `{"sessions":[]}`. ID sai và ID không tồn tại lần lượt trả `400` và `404`. |
| Xác nhận và MySQL | `PATCH /api/sessions/2/confirm` trả `200`. Các ca đã qua ngày, sai trạng thái và gọi lại trả `409`. ID không tồn tại trả `404`. Hai yêu cầu đồng thời cho buổi #3 trả `200` và `409`. So sánh SQL trên 22 dòng sau nhóm ca API xác nhận chỉ cột trạng thái của hai bản ghi đích thay đổi. |
| Đặt buổi | Kết thúc đúng 21:00 với tổng giờ tuần bằng hạn mức trả `201`. Trùng gia sư, trùng học viên và vượt hạn mức tuần trả `409`. Đặt vào thứ Hai tuần kế tiếp trả `201`. Ngày quá khứ, ngày lịch sai, giờ không tròn, kết thúc muộn, quá 3 giờ và thiếu số giờ đều trả `400`. |
| Kiểm tra sai kiểu JSON khi đặt buổi | Mong đợi `400` cho từng ca. Thực tế `hours: 1.5`, `hours: "1"`, `tutorId: 1.5` và `studentId: "7"` đều trả `201`. SQL xác nhận các buổi thử nghiệm #26–#29 được lưu ở trạng thái `PENDING` với `hours = 1`. |
| Chrome | Bảng khớp API, dropdown khớp danh sách học viên, có trạng thái tải và rỗng khi lọc. Nút xác nhận chỉ hiện cho buổi hợp lệ. Nhấp liên tiếp chỉ phát một `PATCH` và tải lại vẫn thấy đã xác nhận. Trang còn dữ liệu cũ hiển thị lỗi `409` thật từ API. |
| Build và tính năng chưa triển khai | `npm run build` thành công. Gradle báo `test NO-SOURCE`. Kiểm tra đường dẫn chi tiết, thêm giờ, hoàn thành và báo cáo đều nhận `404`. Các ca nghiệp vụ tương ứng vẫn `NOT RUN`. |
