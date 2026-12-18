# TutorHub Sessions — Đặc tả nghiệp vụ

## 1. Project Overview

TutorHub Sessions hỗ trợ nhân viên đặt và quản lý buổi học gia sư theo giờ, theo dõi chi phí, điểm thưởng và báo cáo. Phạm vi đặc tả là chức năng nền ở mục 3 và các mục 4.1–4.3.

Backend chạy trên Java 17, Spring Boot 3 và Gradle ở cổng `8080`. Frontend dùng React và Vite ở cổng `5173`. Dữ liệu nghiệp vụ lưu trong MySQL. `TODAY` lấy từ `TUTORHUB_TODAY` trong `tutorhub-sessions/.env`, giữ giá trị bài thi `2026-12-23`. Điều kiện ngày dựa trên ngày lịch của buổi học.

## 2. Actors

| Tác nhân | Vai trò |
|---|---|
| Nhân viên vận hành | Tra cứu, đặt và xác nhận buổi, thêm giờ, xem lịch sử, hoàn thành buổi, nhập số giờ thực học và điểm dùng, xem báo cáo. |
| Học viên | Người được đặt buổi, có hạn mức giờ mỗi tuần và số dư điểm. Nhân viên ghi nhận việc sử dụng điểm của học viên khi hoàn thành. |
| Gia sư | Người dạy buổi học, có môn và đơn giá theo giờ. Nhân viên ghi nhận số giờ thực học nếu gia sư kết thúc sớm. |

## 3. Functional Requirements

| Mã | Mục đề | Yêu cầu |
|---|---|---|
| FR-01 | 3 | Đọc danh sách gia sư và học viên từ MySQL. Hiển thị gia sư, học viên, ngày, giờ, số giờ, tiền và trạng thái của từng buổi. |
| FR-02 | 3 | Đặt buổi theo gia sư, học viên, ngày, giờ bắt đầu và thời lượng. Lưu buổi ở trạng thái `PENDING` và trả kết quả để làm mới danh sách. |
| FR-03 | 4.1 | Sắp danh sách theo ngày giảm dần, giờ bắt đầu tăng dần trong cùng ngày, rồi ID tăng dần khi trùng giờ. Lọc theo trạng thái và học viên, dùng đồng thời hai bộ lọc khi cả hai được chọn. |
| FR-04 | 4.1 | Xác nhận buổi `PENDING` có ngày học từ `TODAY` trở đi. |
| FR-05 | 4.2 | Thêm 1 hoặc 2 giờ mỗi lần, tối đa hai lần cho một buổi. Tính phí riêng theo giờ bắt đầu của từng giờ thêm. Cập nhật buổi và lưu lịch sử của lần thêm giờ. |
| FR-06 | 4.2 | Xem chi tiết buổi và danh sách các lần thêm giờ theo thứ tự xảy ra, gồm giờ kết thúc cũ, giờ kết thúc mới, số giờ, phí và ngày ghi nhận. |
| FR-07 | 4.3 | Hoàn thành buổi đã xác nhận đến ngày học. Nhập số điểm sử dụng và số giờ thực học, tính số tiền thanh toán, điểm thưởng và cập nhật số dư học viên. |
| FR-08 | 4.3 | Quyết toán buổi học bị rút ngắn theo quyết định ở mục 14.1. |
| FR-09 | 4.3 | Xem báo cáo theo khoảng ngày bao gồm hai đầu mút, với thống kê trạng thái, tỷ lệ hủy và số tiền đã thanh toán. Chi tiết tập hợp dữ liệu và shape phản hồi ở mục 4.5 và 9 là đề xuất cần đối chiếu. |

## 4. Business Rules

### 4.1 Đặt buổi

- Gia sư và học viên phải tồn tại. Ngày học phải bằng hoặc sau `TODAY`.
- Giờ bắt đầu phải tròn giờ, từ `08:00`. Thời lượng đặt lần đầu là 1–3 giờ. Giờ kết thúc bằng giờ bắt đầu cộng giờ đặt và được phép bằng `21:00`.
- Mỗi gia sư và mỗi học viên chỉ có tối đa một buổi chưa hủy trên cùng ngày, kể cả khi các khung giờ khác nhau.
- Hạn mức tính cho từng học viên theo tuần chứa `sessionDate`, từ thứ Hai đến hết Chủ nhật. Cộng `hours` của tất cả buổi `PENDING`, `CONFIRMED` và `COMPLETED` trong tuần. Loại `CANCELLED`. Tổng sau khi đặt bằng hạn mức được chấp nhận.
- `price = bookedHours × hourlyRate`. Tạo buổi ở trạng thái `PENDING`. Đơn giá dùng để quyết toán về sau cần phản ánh đơn giá áp dụng tại thời điểm phát sinh.

### 4.2 Danh sách và xác nhận

- Sắp theo `sessionDate DESC, startTime ASC, id ASC`. Áp dụng cùng thứ tự khi lọc.
- Nếu có cả `studentId` và `status`, buổi phải thỏa cả hai điều kiện. Học viên tồn tại nhưng không có buổi phù hợp nhận danh sách rỗng.
- Xác nhận chỉ áp dụng cho `PENDING` với `sessionDate >= TODAY`. Sau thao tác, buổi là `CONFIRMED`. Yêu cầu sai trạng thái hoặc đã qua ngày học trả `409`.

### 4.3 Thêm giờ và lịch sử

- Áp dụng cho `PENDING` hoặc `CONFIRMED` với `sessionDate >= TODAY`. Sau khi thêm, trạng thái giữ nguyên.
- Mỗi lần thêm 1 hoặc 2 giờ. Lần thứ hai được chấp nhận nếu vẫn đạt các điều kiện. Lần thứ ba trả `409`. Giới hạn 3 giờ của đặt mới chỉ áp dụng cho thời lượng ban đầu.
- Giờ thêm đầu tiên bắt đầu từ giờ kết thúc hiện tại. Tính từng giờ theo thời điểm bắt đầu. Trước `18:00` tính 100% đơn giá giờ, từ đúng `18:00` tính 150%. Làm tròn xuống đến VND cho **từng giờ** trước khi cộng. Ví dụ, với đơn giá 200.001 VND, mở rộng từ `17:00` đến `19:00` có phí `200001 + 300001 = 500002` VND.
- Giờ kết thúc mới phải không muộn hơn `21:00`. Kiểm tra bằng tổng thời lượng trên ngày học để tránh phép cộng giờ vòng qua nửa đêm.
- Tính tổng giờ tuần dự kiến bằng giờ của các buổi hợp lệ khác cộng `hours + extraHours` của buổi đang sửa. Tổng bằng hạn mức được chấp nhận, tổng vượt hạn mức trả `409`.
- Cập nhật `hours`, tăng `extensionCount` một đơn vị, cộng phí lần này vào `extensionFee` và giữ `price` của phần đặt ban đầu. Lưu một bản ghi lịch sử cùng transaction. Ghi thất bại ở một bước phải rollback toàn bộ. Các yêu cầu đồng thời phải tuân thủ cùng giới hạn và số lần.

### 4.4 Hoàn thành và điểm thưởng

- Chỉ hoàn thành buổi `CONFIRMED` với `sessionDate <= TODAY`. Không hoàn thành lại để tránh trừ hoặc cộng điểm lần hai.
- Tính `adjustedTotal` theo giờ thực học ở mục 14.1. Nếu học đủ thời lượng đăng ký, `adjustedTotal = price + extensionFee`.
- 1 điểm đổi được 1.000 VND. Số điểm dùng tối đa là `min(student.points, floor(adjustedTotal × 30 / 100000))`. Phép tính lấy phần nguyên sau khi quy đổi 30% số tiền sang điểm. Dùng đúng trần, kể cả trần bằng 0, được chấp nhận. Kiểm tra số dư trước khi cộng điểm thưởng của buổi này.
- `paidAmount = adjustedTotal - pointsUsed × 1000`. `pointsEarned = floor(paidAmount / 10000)`.
- Đặt `status = COMPLETED`, `completedDate = TODAY` và lưu các giá trị quyết toán. Số dư mới bằng `oldPoints - pointsUsed + pointsEarned`. Lưu kết quả buổi và số dư học viên cùng transaction. Yêu cầu lỗi không làm thay đổi bên nào.

### 4.5 Báo cáo theo khoảng ngày

- `from` và `to` là hai ngày hợp lệ, `from <= to`. Một ngày được biểu diễn bằng `from = to`.
- Đề xuất dùng `sessionDate` để chọn các buổi có `from <= sessionDate <= to`, rồi đếm tổng và đếm theo bốn trạng thái. Đề xuất doanh thu là tổng `paidAmount` của các buổi `COMPLETED` trong tập kết quả.
- Đề xuất tỷ lệ hủy tính theo phần trăm trên tổng buổi trong kỳ, làm tròn đến phần trăm nguyên gần nhất theo quy tắc nửa đơn vị làm tròn lên. Ví dụ `1 / 8 × 100 = 12,5%` trả `13`. Khi tổng bằng 0, trả đủ các chỉ số bằng 0.

## 5. Session State Transitions

| Thao tác | Trạng thái trước | Điều kiện ngày | Trạng thái sau |
|---|---|---|---|
| Đặt buổi | Chưa có | `sessionDate >= TODAY` | `PENDING` |
| Xác nhận | `PENDING` | `sessionDate >= TODAY` | `CONFIRMED` |
| Thêm giờ | `PENDING` hoặc `CONFIRMED` | `sessionDate >= TODAY` | Giữ trạng thái trước |
| Hoàn thành | `CONFIRMED` | `sessionDate <= TODAY` | `COMPLETED` |

`CANCELLED` là trạng thái mà hệ thống đọc, lọc và thống kê từ dữ liệu hiện có. Các thao tác xác nhận, thêm giờ và hoàn thành bị từ chối trên cả `COMPLETED` lẫn `CANCELLED`. Buổi `CONFIRMED` chỉ có thể được xác nhận một lần.

## 6. Input Validation

| Đầu vào | Điều kiện |
|---|---|
| `id`, `tutorId`, `studentId` | Số nguyên dương trong miền ID `BIGINT` có dấu. Tham số đường dẫn và query dùng chữ số thập phân. Trong JSON body, ID là số nguyên JSON. ID hợp lệ không tồn tại trả `404`. |
| `status` | Lọc theo một trong `PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED`. Bỏ tham số hoặc dùng giá trị rỗng để bỏ lọc trạng thái. Bỏ `studentId` để xem tất cả học viên. |
| `sessionDate`, `from`, `to` | Bắt buộc theo từng endpoint. Chuỗi `YYYY-MM-DD` biểu diễn ngày lịch hợp lệ. Ngày đặt buổi nhỏ hơn `TODAY` trả `400` theo API đặt buổi hiện có. Khoảng báo cáo đảo ngược trả `400`. |
| `startTime`, `hours` | Bắt buộc khi đặt buổi. `startTime` có dạng `HH:00`. `hours` là số nguyên JSON từ 1 đến 3. Kiểm tra cả giờ kết thúc. |
| `extraHours` | Bắt buộc, số nguyên JSON là 1 hoặc 2. |
| `actualHours` | Tùy chọn. Bỏ trường thì dùng `hours`. Nếu gửi, giá trị phải là số nguyên JSON từ 1 đến `hours`. |
| `pointsUsed` | Trong API đề xuất, trường bắt buộc và dùng `0` cho ca không dùng điểm. Chấp nhận số nguyên JSON không âm. Thiếu, `null`, âm, thập phân, chuỗi kể cả `"0"`, boolean hoặc giá trị tràn kiểu đều trả `400`. Số nguyên hợp lệ vượt số dư hoặc trần 30% trả `409`. |

Kiểm tra kiểu trước khi ép kiểu. Các trường nguyên không chấp nhận `1.0`, `1.5` hoặc `"1"`. Các trường bắt buộc thiếu hoặc `null` trả `400`. Trong hợp đồng đề xuất, `actualHours: null` trả `400`, còn UI để trống thì bỏ trường khỏi JSON.

## 7. Error Handling

Mọi lỗi API trả JSON dạng `{"error":"..."}`. Thông báo chỉ ra trường, tài nguyên hoặc điều kiện nghiệp vụ bị vi phạm. UI hiển thị thông báo và giữ dữ liệu nhập để nhân viên có thể sửa.

| HTTP | Điều kiện |
|---|---|
| `400 Bad Request` | JSON sai cú pháp, thiếu hoặc sai kiểu, giá trị ngoài miền đầu vào, ngày hoặc bộ lọc sai, `from > to`, hoặc ngày đặt buổi trong quá khứ theo hợp đồng hiện có. |
| `404 Not Found` | ID hợp lệ của gia sư, học viên hoặc buổi học không tồn tại. |
| `409 Conflict` | Hợp lệ về kiểu nhưng xung đột với buổi cùng ngày, hạn mức tuần, trạng thái, điều kiện ngày của thao tác trên buổi đã lưu, giới hạn 2 lần thêm, mốc kết thúc của lần thêm, số dư điểm hoặc trần 30%. |

Khi thao tác thất bại, trạng thái buổi, tổng phí, lịch sử và số dư điểm liên quan phải nhất quán với trạng thái trước thao tác. Nội dung lỗi và bằng chứng kiểm thử không chứa bí mật.

## 8. Database Requirements

| Dữ liệu | Yêu cầu lưu trữ |
|---|---|
| `tutors`, `students` | Giữ định danh MySQL, tên, môn, đơn giá giờ, hạn mức tuần và số dư điểm theo schema hiện có. |
| `sessions` | Giữ khóa ngoại gia sư, học viên và các trường ngày, giờ bắt đầu, `hours`, `price`, trạng thái, tổng số lần thêm, tổng phí thêm, điểm dùng, tiền đã trả, điểm thưởng và ngày hoàn thành. Giờ kết thúc suy ra từ giờ bắt đầu cộng `hours`. |
| Lịch sử thêm giờ | Bảng `session_extensions` lưu `id`, khóa ngoại `session_id`, `old_end_time`, `new_end_time`, `extra_hours`, `fee` và `extended_date` bằng `TODAY`. Lịch sử được sắp theo ID tăng dần. |
| Quyết toán | Bổ sung `actual_hours` và `adjusted_total`. Giữ tương thích dữ liệu cũ có giá trị thiếu ở cột mới. Lưu tiền VND và điểm bằng số nguyên. Dùng transaction cho cập nhật buổi cùng lịch sử hoặc cùng số dư học viên. |

Thiết kế schema và luồng khởi tạo phải chạy với [init.sql gốc](../tutorhub-sessions/database/init.sql) và bộ dữ liệu khác cùng cấu trúc. Không chỉnh seed để đạt nghiệm thu. Dữ liệu gốc có buổi đã có `extensionCount` và `extensionFee` nhưng thiếu bản ghi từng lần thêm, và buổi hoàn thành chưa có hai cột quyết toán mới. Giữ các tổng đã lưu, dùng `paidAmount` hiện có để đọc số tiền đã thu và chỉ hiển thị lịch sử thực sự có. Mục 14.2 ghi phần cần đối chiếu khi quyết toán rút ngắn một buổi cũ thiếu chi tiết phí.

Hibernate tạo bảng lịch sử khi khởi động với cấu hình `ddl-auto=update`. Nếu đã có bảng từ Task 3.1, bước nâng cấp đổi tên `created_date` thành `extended_date` và giữ lại giá trị cũ trong cột `hourly_rate`. Các lần ghi mới chỉ cần các cột trong schema hiện tại.

## 9. API Specification

Các API dùng JSON. Giữ đường dẫn và cấu trúc phản hồi thành công hiện có khi mở rộng. Các đường dẫn mới, tên field báo cáo và request hoàn thành dưới đây là hợp đồng đề xuất.

| Method và path | Đầu vào | Phản hồi thành công |
|---|---|---|
| `GET /api/health` | Không | `200`, `{ok, today}`. |
| `GET /api/tutors` | Không | `200`, `{tutors}` chứa `id`, `name`, `subject`, `hourlyRate`. |
| `GET /api/students` | Không | `200`, `{students}` chứa `id`, `name`, `weeklyHourLimit`, `points`. |
| `GET /api/sessions` | Query tùy chọn `status`, `studentId` | `200`, `{sessions}` theo thứ tự FR-03. |
| `POST /api/sessions` | `{tutorId, studentId, sessionDate, startTime, hours}` | `201`, `{session}` chứa buổi mới `PENDING`. |
| `GET /api/sessions/{id}` | ID buổi | `200`, `{session, history}`. Lịch sử xếp từ lần cũ đến lần mới và có thể rỗng. |
| `POST /api/sessions/{id}/confirm` | ID buổi | `200`, `{session}` với trạng thái `CONFIRMED`. |
| `GET /api/sessions/{id}/extensions` | ID buổi | `200`, `{history}` chứa các lần thêm giờ đã lưu theo ID tăng dần hoặc mảng rỗng khi chưa có bản ghi. ID buổi không tồn tại trả `404`. |
| `POST /api/sessions/{id}/extensions` | ID buổi, `{extraHours}` | `200`, `{session, fee, history}`, trong đó `fee` là phí phát sinh của lần này và `history` là toàn bộ lịch sử đã lưu của buổi. |
| `POST /api/sessions/{id}/complete` | ID buổi, `{pointsUsed, actualHours?}` | `200`, `{session}` chứa kết quả quyết toán và số dư điểm học viên đã cập nhật. |
| `GET /api/reports/sessions?from=YYYY-MM-DD&to=YYYY-MM-DD` | Hai tham số ngày bắt buộc | `200`, `{from, to, totalSessions, pendingSessions, confirmedSessions, completedSessions, cancelledSessions, cancellationRate, totalPaidAmount}`. `cancellationRate` tính theo phần trăm nguyên và `totalPaidAmount` tính theo VND. |

`session` trả thông tin gia sư, học viên, thời gian, tiền và trạng thái, cùng các trường thêm giờ và quyết toán khi có. Lỗi dùng hợp đồng ở mục 7.

## 10. UI Requirements

- Giữ biểu mẫu đặt buổi và bảng hiện tại. Tải gia sư, học viên, `TODAY` từ API và lấy dữ liệu buổi từ backend. Giá trị mặc định của biểu mẫu phải phù hợp dữ liệu API hoặc để nhân viên chọn.
- Bảng hiển thị hai bộ lọc, có lựa chọn cho mọi trạng thái và mọi học viên. Hiển thị thông báo khi không có buổi khớp. Làm mới danh sách theo bộ lọc đang dùng sau thao tác thành công.
- Hiển thị thao tác xác nhận, thêm giờ và hoàn thành cho buổi đủ điều kiện theo ngày và trạng thái. Backend vẫn kiểm tra điều kiện khi nhận yêu cầu. Buổi ở đúng `TODAY` có thể chuyển từ xác nhận sang hoàn thành trong cùng ngày.
- Chi tiết buổi hiển thị giờ, giá gốc, phí thêm và lịch sử. Form thêm giờ cho chọn 1 hoặc 2 giờ. Sau thành công, cập nhật giờ kết thúc, tổng phí và lịch sử.
- Form hoàn thành cho nhập `actualHours` và `pointsUsed`, hiển thị số dư điểm và kết quả quyết toán do API trả về. Giá trị UI mặc định cho điểm là 0. Form báo cáo có hai ngày, hiển thị kết quả kể cả khi tất cả chỉ số bằng 0.

## 11. Edge Cases

| Trường hợp | Kết quả mong đợi |
|---|---|
| `sessionDate < TODAY` | Đặt buổi trả `400`. Xác nhận và thêm giờ trả `409` nếu là buổi đã lưu. Có thể hoàn thành buổi `CONFIRMED`. |
| `sessionDate = TODAY` | Có thể đặt, xác nhận, thêm giờ và hoàn thành khi thỏa trạng thái và các điều kiện tương ứng. |
| `sessionDate > TODAY` | Có thể đặt, xác nhận và thêm giờ. Hoàn thành trả `409`. |
| Giờ kết thúc đúng `21:00` hoặc sau đó | Đúng `21:00` được chấp nhận. Muộn hơn trả `400` khi đặt và `409` khi thêm. |
| Bắt đầu giờ thêm đúng `18:00` hoặc vắt qua mốc | Giờ bắt đầu đúng `18:00` tính 150%. Với `17:00–19:00`, tính lần lượt 100% và 150%. |
| Tuần và hạn mức | Tính từ thứ Hai đến hết Chủ nhật, kể cả khi qua năm. Loại `CANCELLED`. Tổng bằng hạn mức được phép, vượt hạn mức trả `409`. Buổi đã hoàn thành dùng `hours` đã đăng ký. |
| Thêm giờ lần hai hoặc lần ba | Lần hai có thể thành công. Lần ba trả `409` và không phát sinh lịch sử hay phí. |
| Dùng đúng trần hoặc vượt trần 30% | Đúng trần hợp lệ nếu đủ số dư. Vượt trần dù còn dư điểm trả `409`. |
| Dùng quá số dư | Trả `409`, kể cả khi số điểm vẫn nằm trong trần 30%. |
| Điểm là số âm, thập phân, chuỗi hoặc thiếu | Trả `400`. Trường hợp không dùng điểm gửi JSON số nguyên `0` theo hợp đồng đề xuất. |
| Giờ thực học thiếu hoặc ngoài miền | Bỏ `actualHours` thì tính đủ `hours`. Ngoài miền `1..hours` hoặc sai kiểu trả `400`. |
| Báo cáo rỗng hoặc tỷ lệ hủy đúng nửa đơn vị | Báo cáo rỗng trả `200` và chỉ số 0. Ví dụ tỷ lệ `12,5%` làm tròn thành `13%` theo quy tắc đề xuất. |
| Buổi có ngày bằng `from` hoặc `to` | Cả hai ngày đều được tính. `from = to` lấy đúng ngày đó. |

## 12. Acceptance Criteria

| Mã | Ca nghiệm thu | Kết quả mong đợi |
|---|---|---|
| AC-01 | Đọc danh sách và đặt buổi với gia sư, học viên có thật, một ngày hợp lệ, giờ tròn và còn hạn mức. Kiểm tra ca trùng ngày của từng vai trò và ca đặt hết tuần. | Danh sách đến từ MySQL. Đặt thành công trả `201`, lưu `PENDING` đúng giá, và vẫn đọc được từ API. Ca trùng hoặc vượt tuần trả `409`. Buổi đã hủy không cản một lượt đặt hợp lệ. |
| AC-02 | Lấy riêng các buổi của ngày `2026-12-23` từ danh sách trên seed gốc. Lọc học viên 3 và kết hợp trạng thái. Thử `studentId` sai kiểu và ID hợp lệ chưa tồn tại. | Thứ tự ID của ngày đó là `1, 3, 2`. Các dòng sau khi lọc thỏa mọi điều kiện. Hai ca lỗi tương ứng là `400` và `404`. |
| AC-03 | Xác nhận buổi `PENDING` vào đúng `TODAY`. Thử buổi trước `TODAY`, buổi sai trạng thái và ID không tồn tại. | Ca hợp lệ chuyển `CONFIRMED`. Các ca lỗi trả `409`, `409`, `404` và không đổi dữ liệu. |
| AC-04 | Thêm giờ chỉ trước `18:00`, bắt đầu đúng `18:00`, và thêm hai giờ từ `17:00`. Kiểm tra buổi dài hơn 3 giờ và giới hạn `21:00`. | Phí tương ứng theo từng giờ là 100%, 150%, và tổng của 100% với 150%. Buổi có thể dài hơn 3 giờ. Đúng `21:00` thành công, sau `21:00` trả `409`. |
| AC-05 | Thử tổng tuần bằng và vượt hạn mức, kiểm tra qua ranh giới Chủ nhật/thứ Hai, thêm lần hai/lần ba, `extraHours` sai và buổi trước `TODAY`. Đọc lại lịch sử. | Ca đạt hạn mức và lần hai hợp lệ thành công. Các ca sai trả lỗi theo mục 7. Chỉ yêu cầu thành công cập nhật buổi và tạo đúng một bản ghi lịch sử. |
| AC-06 | Hoàn thành buổi đúng ngày hoặc đã qua với 0 điểm, điểm hợp lệ và đúng trần 30%. Thử lại chính buổi đã hoàn thành. | Kết quả tiền, điểm và trạng thái khớp công thức. Yêu cầu lặp trả `409`, số dư chỉ cập nhật một lần. |
| AC-07 | Thử dùng quá 30%, quá số dư, điểm âm, thập phân, dạng chuỗi và trường thiếu. Thử hoàn thành buổi tương lai. | Quá trần, quá số dư và buổi tương lai trả `409`. Điểm sai kiểu hoặc thiếu trả `400`. Buổi và học viên giữ nguyên dữ liệu. |
| AC-08 | Dùng buổi #1 của seed gốc, `actualHours = 1`, `pointsUsed = 0`. Kiểm tra thêm ca rút ngắn có giờ thêm đã ghi nhận. | Buổi #1 lưu `actualHours = 1`, `adjustedTotal = 200000`, `paidAmount = 200000`, `pointsEarned = 20`. Với buổi có giờ thêm, tính tiền các giờ đầu theo thứ tự và đúng mức phí. `price`, `extensionFee` và `hours` giữ nguyên. |
| AC-09 | Báo cáo có bản ghi ở mỗi đầu mút, một khoảng rỗng, một kỳ có tỷ lệ hủy đúng nửa đơn vị và khoảng có `from > to`. | Đếm cả `from` và `to`. Kỳ rỗng nhận các số 0. Tỷ lệ nửa đơn vị làm tròn lên theo đề xuất. Khoảng đảo ngược trả `400`. |
| AC-10 | Khởi tạo môi trường kiểm thử từ `init.sql` gốc, đối chiếu dữ liệu cũ và chạy luồng trên một bộ dữ liệu khác cùng cấu trúc. | Luồng đọc/ghi dùng MySQL, hoạt động với ID và giá khác seed. Dữ liệu lịch sử hiện có vẫn đọc được. |

Đây là kết quả mong đợi để triển khai và nghiệm thu sau. Ca dùng ID hoặc ngày cụ thể chỉ làm đối chiếu với seed gốc.

## 13. Out of Scope

- Đăng nhập, đăng ký và phân quyền mới.
- Cổng thanh toán trực tuyến.
- Gửi email, SMS.
- Triển khai mới việc đổi lịch hoặc hủy buổi nếu đề không yêu cầu.
- Quản lý lương gia sư.
- Thay đổi framework hoặc triển khai cloud.
- Tính giờ thực học theo phút hoặc hoàn tiền sau khi hoàn thành.

## 14. Business Decision Record

### 14.1 Buổi học bị rút ngắn do gia sư — đã chốt

**Câu hỏi** · Học viên trả bao nhiêu khi gia sư dạy ít hơn số giờ đã đăng ký?

**Quyết định** · Nhân viên nhập `actualHours` trong form hoàn thành. Bỏ trống thì mặc định bằng tổng `hours`. Nếu nhập, giá trị phải là số nguyên từ 1 đến `hours`. Học viên trả tiền cho các giờ đã học thực tế. Tính từ giờ bắt đầu theo thứ tự thời gian, dùng đơn giá đặt buổi cho phần đặt ban đầu và mức phí tương ứng cho từng giờ thêm đã học.

Lưu `actualHours` và `adjustedTotal` vào MySQL. Giữ `price`, `extensionFee` và `hours` đã đăng ký trước khi hoàn thành. Tính trần điểm trên `adjustedTotal`, sau đó tính `paidAmount = adjustedTotal - pointsUsed × 1000` và `pointsEarned = floor(paidAmount / 10000)`. Cập nhật điểm học viên trong cùng transaction với hoàn thành. Hạn mức tuần tiếp tục dùng `hours` đã đăng ký. Phạm vi hỗ trợ là giờ nguyên và kết thúc ở bước hoàn thành buổi.

**Lý do** · Bảo đảm quyền lợi học viên, giữ được dữ liệu lịch sử và dễ kiểm chứng.

**Ca kiểm** · Buổi #1 đặt 2 giờ với giá 400.000 VND. Nhập `actualHours = 1` và `pointsUsed = 0`. Mong đợi `adjustedTotal = 200000`, `paidAmount = 200000`, `pointsEarned = 20`.

### 14.2 Chi tiết cần đối chiếu với bản đề đầy đủ

- **Sắp xếp.** Thứ tự `DESC, ASC, ASC` được đối chiếu với patch, phiếu nộp bài và ca nghiệm thu. Quy tắc thêm giờ, kể cả làm tròn xuống từng giờ, đã được chốt ở mục 4.3.
- **Hợp đồng API và báo cáo.** Đường dẫn mới, trường và nhóm chỉ số báo cáo, ngày dùng để đối chiếu khoảng, mẫu số tỷ lệ hủy, cách hiển thị phần trăm và quy ước gửi `pointsUsed = 0` là đề xuất trong tài liệu. Cần đối chiếu bản đề để xác nhận báo cáo có yêu cầu thêm chỉ số, phân nhóm hoặc có thứ tự riêng.
- **Buổi cũ thiếu chi tiết phí.** Cần chốt cách xác định đơn giá gốc và từng giờ đã cộng phí khi chỉ có giá tổng, nếu buổi cũ bị rút ngắn. Chỉ quyết toán số tiền có thể xác định từ dữ liệu đáng tin cậy. Không tạo lịch sử giả hoặc áp đơn giá hiện tại cho giờ quá khứ khi không có căn cứ.
