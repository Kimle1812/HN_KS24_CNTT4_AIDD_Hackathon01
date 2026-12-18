# Quy ước dự án TutorHub Sessions

Áp dụng cho toàn bộ repository. Mỗi quy ước dưới đây kèm cách kiểm chứng khi thay đổi có liên quan.

## Công nghệ và kiến trúc

| # | Quy ước | Cách kiểm chứng |
|---|---|---|
| 1 | Backend dùng Java 17, Spring Boot 3 và Gradle Wrapper. Trên Windows, chạy wrapper từ `tutorhub-sessions/backend`. Backend dùng cổng `8080`. | Đối chiếu Java toolchain và Spring Boot plugin trong [build.gradle](tutorhub-sessions/backend/build.gradle), cổng trong `application.properties` và chạy `gradlew.bat` cho các kiểm thử backend liên quan. |
| 2 | Frontend dùng React + Vite ở cổng `5173`, gọi `/api` qua proxy Vite khi phát triển. Database dùng MySQL qua Spring Data JPA. | Kiểm tra `frontend/package.json`, `frontend/vite.config.js` và MySQL Connector/J trong `backend/build.gradle`. Khi đổi frontend, chạy `npm run build` trong `tutorhub-sessions/frontend` và kiểm tra luồng bị ảnh hưởng. |
| 3 | Giữ cấu trúc package `com.tutorhub`, ưu tiên tái sử dụng lớp hiện có và giữ cách đặt tên, định dạng của mã lân cận. Dùng tiếng Anh có nghĩa cho tên file, class, method, variable, table và column mới. Dùng `PascalCase` cho class, `camelCase` cho method và variable, `snake_case` cho table và column. Giữ hợp đồng API và luồng đặt buổi hiện có trừ phần được yêu cầu đổi. | Đọc diff để kiểm tra vị trí, tên và định dạng. Nếu sửa đường đi của luồng đặt buổi, kiểm tra lại ca tạo thành công và các ca lỗi bị ảnh hưởng. |
| 4 | Controller nhận request, chuyển cho Service và trả HTTP response. Service điều phối nghiệp vụ. Repository thực hiện truy vấn và lưu dữ liệu qua JPA. Dùng constructor injection theo mã hiện tại. | Lần theo endpoint từ Controller đến Service và Repository. Kiểm tra Controller gọi Service và truy vấn nằm trong Repository. |
| 5 | Đặt quy tắc trạng thái, hạn mức tuần, tính phí, sử dụng và tích điểm trong Service. Controller chỉ xử lý dữ liệu ở biên HTTP và mã phản hồi. | Đọc phần diff của Controller để kiểm tra vị trí các phép tính và quyết định nghiệp vụ. Chạy ca nghiệp vụ qua API để kiểm tra kết quả. |
| 6 | Đặt thao tác ghi nhiều bảng trong cùng một transaction ở Service, dùng `@Transactional` tại phương thức được gọi qua Spring. Các bản ghi liên quan phải cùng được lưu hoặc cùng rollback. | Kiểm tra transaction bao trùm mọi lần ghi. Với thao tác bị sửa, chạy ca thành công và ca rollback khi lần ghi sau thất bại trong database kiểm thử, rồi truy vấn các bảng liên quan. |

## Validation và phản hồi API

| # | Quy ước | Cách kiểm chứng |
|---|---|---|
| 7 | Kiểm tra body, query và path parameter ở backend. Xử lý trường bắt buộc bị thiếu, `null`, rỗng, sai kiểu, tràn miền biểu diễn và trường hợp biên theo hợp đồng API. Trường nguyên phải được kiểm tra trước khi có thể bị Jackson ép từ số thập phân. Dùng `YYYY-MM-DD` cho ngày và kiểm tra ngày lịch thực. | Gọi API với giá trị thiếu, sai kiểu, sai định dạng và với giá trị sát, đúng hoặc vượt giới hạn liên quan. Kiểm tra yêu cầu lỗi không ghi dữ liệu. |
| 8 | Chuẩn hóa lỗi API thành JSON `{"error":"..."}`. Tái sử dụng `ApiException`, `ApiErrorResponse` và `GlobalExceptionHandler`. Nội dung lỗi phải chỉ ra điều kiện cần sửa và tránh tiết lộ thông tin bí mật. | Kiểm tra HTTP status, JSON content type và trường `error` là chuỗi qua API, bao gồm lỗi nghiệp vụ và lỗi đọc payload. |
| 9 | Dùng HTTP `400` khi đầu vào không hợp lệ, `404` khi tài nguyên có định danh hợp lệ nhưng không tồn tại và `409` khi yêu cầu vi phạm quy tắc nghiệp vụ. | Gọi API với một đầu vào sai, một ID hợp lệ không tồn tại và một yêu cầu xung đột với trạng thái hoặc hạn mức hiện tại, khi endpoint có các nhánh tương ứng. |

## Cấu hình, dữ liệu và schema

| # | Quy ước | Cách kiểm chứng |
|---|---|---|
| 10 | Lấy ID, tên gia sư, tên học viên, ngày học và đơn giá từ request hợp lệ, dữ liệu MySQL hoặc API tương ứng. Tránh nhúng giá trị mẫu vào logic, truy vấn và lựa chọn mặc định của giao diện. | Đọc diff và kiểm tra luồng thay đổi bằng dữ liệu có ID hoặc giá trị khác với seed, dùng bộ dữ liệu cùng cấu trúc. |
| 11 | Đọc `TODAY` từ `TUTORHUB_TODAY` trong `tutorhub-sessions/.env` qua cấu hình Spring và giữ giá trị bài thi `2026-12-23`. Dùng ngày cấu hình này cho nghiệp vụ và lấy ngày hiển thị qua API. Không thêm fallback bằng ngày cố định hoặc ngày hệ thống. | Kiểm tra luồng `.env` → `application.properties` → Service. Xác nhận tiến trình chạy từ `backend/` nhận đúng nguồn cấu hình và `GET /api/health` trả ngày bài thi. Một kết quả health trùng ngày mặc định có sẵn chưa đủ để chứng minh `.env` đã được đọc. |
| 12 | Lưu tiền theo số nguyên VND và lưu điểm theo số nguyên. Dùng kiểu số nguyên phù hợp miền giá trị trong Java và MySQL. Khi có phép tính tỷ lệ, áp dụng cách làm tròn theo đặc tả và kiểm tra tràn số. | Đối chiếu kiểu trường entity và schema. Thử phép tính có phần lẻ trung gian hoặc giá trị biên nếu liên quan, rồi kiểm tra số lưu trong MySQL và số trả về từ API. |
| 13 | Giữ nguyên `sample-agent.diff`. Khi được giao phản biện, đọc file và ghi nhận xét vào nơi được yêu cầu. | Kiểm tra `git diff HEAD -- sample-agent.diff` trong phạm vi thay đổi của task. |
| 14 | Giữ nguyên dữ liệu mẫu trong [init.sql](tutorhub-sessions/database/init.sql). Mọi dữ liệu bổ sung phục vụ kiểm thử phải ở môi trường kiểm thử và được tạo độc lập với seed gốc. | Đọc diff của `init.sql` và đối chiếu các câu `INSERT` với bản gốc. |
| 15 | MySQL là nguồn dữ liệu nghiệp vụ. React đọc và ghi qua API. Không dùng mock data, dữ liệu giữ trong bộ nhớ ứng dụng hoặc `localStorage` để thay thế dữ liệu lưu trong MySQL. | Sau thao tác ghi qua API, truy vấn bản ghi liên quan trong MySQL và kiểm tra API vẫn đọc được kết quả sau khi khởi động lại ứng dụng nếu cần kiểm tra độ bền dữ liệu. |
| 16 | Thay đổi schema phải tương thích với dữ liệu đang có và với việc khởi tạo lại bằng `init.sql` gốc. Đưa các bổ sung schema qua cơ chế khởi tạo hoặc migration được sử dụng trong task. Chỉ chạy script reset gốc trên MySQL kiểm thử có thể xóa vì script chứa `DROP DATABASE`. | Trên MySQL kiểm thử tách biệt, chạy `init.sql` gốc, áp dụng luồng khởi tạo schema của ứng dụng rồi kiểm tra endpoint bị ảnh hưởng. Kiểm tra thêm đường nâng cấp từ schema cũ với dữ liệu sẵn có nếu thay đổi cần hỗ trợ dữ liệu đang sử dụng. |

## Git, kiểm thử và bàn giao

| # | Quy ước | Cách kiểm chứng |
|---|---|---|
| 17 | Không commit `.env`, bí mật, `build/`, `.gradle/`, `node_modules/` hoặc `dist/`. Không đưa giá trị bí mật vào log hoặc `submission.md`. | Dùng `git check-ignore` cho các đường dẫn tương ứng. Kiểm tra `git status --short`, danh sách file staged và nội dung diff trước khi bàn giao, tránh in bí mật vào đầu ra. |
| 18 | Mỗi task phải có kiểm tra thực tế phù hợp phạm vi, `git diff --stat` và báo cáo. Với backend, chạy `./gradlew.bat test` từ `tutorhub-sessions/backend` khi liên quan và dùng API/MySQL thật cho ca nghiệm thu nghiệp vụ. Với frontend, chạy build và kiểm tra luồng liên quan. Với task tài liệu, kiểm tra đường dẫn, nội dung, cấu hình tài liệu và phạm vi Git. | Ghi lệnh hoặc thao tác đã chạy, đầu vào, kết quả mong đợi và kết quả thực tế. Đọc `git diff`, `git diff --stat` và `git status --short`. Vì Git bỏ qua file untracked trong diff thường, dùng `git diff --no-index` hoặc đọc trực tiếp từng file mới, đồng thời ghi nhận chúng trong báo cáo. |
| 19 | Chỉ ghi bằng chứng thực sự quan sát được. Nếu thao tác chưa chạy, bị chặn, hoặc test không có ca thực thi, ghi rõ tình trạng và lý do. | Đối chiếu báo cáo với đầu ra lệnh, HTTP response, build hoặc truy vấn đã chạy. Kết luận phải khớp với bằng chứng và kết quả mong đợi. |
| 20 | Chỉ làm task hiện tại. Trước khi sửa, kiểm tra `git status`, đọc source và nêu phạm vi, nguyên nhân hoặc mục tiêu cùng các file dự kiến sửa. Giữ nguyên thay đổi có sẵn của người dùng. Dừng sau báo cáo để người dùng kiểm tra trước khi commit hoặc chuyển task. | So sánh trạng thái Git trước và sau, đọc diff để rà phạm vi, liệt kê vấn đề còn tồn tại và xác nhận HEAD chưa đổi nếu chưa được phép commit. |
