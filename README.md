# RoK Macro

Ứng dụng tự động thao tác cho **Rise of Kingdoms** (hỗ trợ cả **RoK Gamota** và **RoK Quốc tế**), thiết kế chuẩn màn hình ngang đa thiết bị.

## Tính năng chính
- **Chạm thật trên game** qua `AccessibilityService` (`dispatchGesture`)
- **Thanh điều khiển nổi kéo thả** tự chuyển **dạng ngang gọn** khi xoay màn hình chơi game
- **3 chế độ tự động hóa**:
  - **Record (Ghi thao tác)**: thời gian ghi **không giới hạn** (`HH:MM:SS`), lưu chính xác độ trễ
  - **Manual (Thủ công)**: đặt điểm chạm, mũi tên vuốt, hành động hệ thống (Back/Home/Recents/Chụp màn hình/Chờ)
  - **Combination (Kết hợp)**: nối nhiều kịch bản thành chuỗi với tốc độ, số vòng lặp, chống lặp ngẫu nhiên (`±ms`, `±px`)
- **Chuẩn màn hình ngang**: `16:9`, `20:9`, `Máy bảng 4:3`, `Toàn màn hình`
- **Hỗ trợ 2 phiên bản game**:
  - RoK Gamota (`com.rok.gp.vn`)
  - RoK Quốc tế (`com.lilithgame.roc.gp`)
- **Kịch bản mẫu Rise of Kingdoms** nạp sẵn + xuất/nhập **JSON** + hỗ trợ lệnh **Tasker / MacroDroid Intent**

## Cách tải file APK từ GitHub
1. Đẩy mã nguồn này lên GitHub (bấm nút **GitHub** trong AI Studio).
2. Mở repository trên GitHub → chọn tab **Actions** (đợi khoảng 2–4 phút cho workflow **Build RoK Macro APK** chạy xong).
3. Vào mục **Releases** (hoặc **Actions → chọn lần chạy mới nhất → Artifacts → RoK-Macro-APK**) để tải **`RoK-Macro-debug.apk`**.
4. Cài đặt APK lên điện thoại Android.

## Cách kích hoạt khi sử dụng lần đầu
1. Mở **RoK Macro** → bấm **Bật Trợ năng**.
2. Tìm **RoK Macro Tự động chạm** và bật lên.
   *(Trên Android 13/14/15 nếu bị mờ, vào Cài đặt → Ứng dụng → RoK Macro → menu `⋮` → **Cho phép cài đặt bị hạn chế** rồi quay lại bật Trợ năng.)*
3. Quay lại app, chọn **RoK Gamota** hoặc **RoK Quốc tế**, rồi bấm **Mở game** hoặc **Mở thanh nổi**.

> **Lưu ý**: Ứng dụng sử dụng `BIND_ACCESSIBILITY_SERVICE` để thực hiện thao tác chạm màn hình thật, nên phù hợp cài trực tiếp qua APK (không đăng lên Google Play Creator Program).
