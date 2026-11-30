# Nguyen Minh scan (Ứng dụng quét tài liệu Android)

Ứng dụng Android viết bằng **Kotlin + Jetpack Compose + Google ML Kit Document Scanner**, giao diện tiếng Việt, tương thích **Samsung Galaxy S24** (Android 14/15).

## Cách tạo file `.apk` bằng GitHub (không cần cài Android Studio)
1. Giải nén file `NguyenMinhScan_Android.zip` trên máy tính hoặc điện thoại.
2. Đăng nhập GitHub và tạo một kho chứa mới (**New repository**), đặt tên ví dụ `nguyen-minh-scan` (chọn Public hoặc Private đều được).
3. Tải toàn bộ các file và thư mục **bên trong** thư mục `NguyenMinhScan` lên kho đó (đảm bảo có thư mục `.github/workflows/build-apk.yml` ở cấp gốc của repo).
4. Vào tab **Actions** trên GitHub -> chọn **Build Android APK** -> chờ khoảng 2-4 phút để hệ thống tự build xong (dấu tích xanh).
5. Bấm vào lần chạy vừa xong, kéo xuống mục **Artifacts** và tải **`NguyenMinhScan-APK`** về máy.
6. Giải nén để lấy file `app-debug.apk`, mở trên **Samsung S24** và bấm Cài đặt (nếu máy hỏi quyền cài đặt từ nguồn không xác định thì chọn Cho phép).
