package com.example.btlptudd_nhm11.core.utils;

/**
 * Bảng hằng số khóa truyền dữ liệu (Intent extras / Fragment arguments) dùng chung toàn app.
 * Giúp đồng bộ tên khóa giữa các thành viên (Admin / Nhân viên / các màn hình chức năng),
 */
public final class IntentsKey {

    private IntentsKey() {
        // Ngăn khởi tạo instance vì đây là lớp chứa hằng số dùng chung
    }

    // 1. NGƯỜI DÙNG & PHÂN QUYỀN (User / Auth / Role)
    /** ID người dùng hiện tại (tương ứng userId / UID Firebase Auth) */
    public static final String EXTRA_USER_ID = "extra_user_id";

    /** Vai trò tài khoản đang đăng nhập ("ADMIN" hoặc "EMP") */
    public static final String EXTRA_USER_ROLE = "extra_user_role";

    /** Cờ boolean đánh dấu nhanh quyền Admin (true nếu là ADMIN, false nếu là EMP) */
    public static final String EXTRA_IS_ADMIN = "extra_is_admin";

    /** ID nhân viên cụ thể khi Admin xem/sửa hồ sơ hoặc phân công quản lý */
    public static final String EXTRA_EMPLOYEE_ID = "extra_employee_id";

    /** Cờ báo hiệu mở thẳng khu vực quản lý nhân viên từ màn Cài đặt / thông báo */
    public static final String EXTRA_OPEN_EMPLOYEE_MANAGEMENT = "extra_open_employee_management";

    // 2. TÒA NHÀ & PHÒNG TRỌ (Building & Room)
    /** ID tòa nhà (buildingId) để lọc tầng, danh sách phòng hoặc cấu hình giá theo tòa */
    public static final String EXTRA_BUILDING_ID = "extra_building_id";

    /** Tên tòa nhà để hiển thị tiêu đề / breadcrumb khi chuyển sang màn con */
    public static final String EXTRA_BUILDING_NAME = "extra_building_name";

    /** Số tầng (floor / floorNumber) khi lọc hoặc thêm phòng theo tầng */
    public static final String EXTRA_FLOOR_NUMBER = "extra_floor_number";

    /** ID phòng trọ (roomId) — dùng khi mở chi tiết phòng, thêm khách thuê, ghi điện nước, báo sự cố */
    public static final String EXTRA_ROOM_ID = "extra_room_id";

    /** Tên/số phòng (roomName, ví dụ "P.101") để hiển thị nhanh trên màn đích */
    public static final String EXTRA_ROOM_NAME = "extra_room_name";

    /** Trạng thái phòng hiện tại (ví dụ "VACANT", "OCCUPIED", "MAINTENANCE") */
    public static final String EXTRA_ROOM_STATUS = "extra_room_status";

    /** Giá thuê phòng mặc định hoặc hiện tại (double, đơn vị VNĐ) */
    public static final String EXTRA_ROOM_PRICE = "extra_room_price";

    /** Tiền cọc phòng (double, đơn vị VNĐ) truyền sang màn hợp đồng / thêm khách */
    public static final String EXTRA_DEPOSIT_AMOUNT = "extra_deposit_amount";

    /** Chế độ màn hình phòng/khách thuê: true = mở form thêm khách thuê mới, false = xem chi tiết/hồ sơ */
    public static final String EXTRA_IS_ADD_TENANT_MODE = "extra_is_add_tenant_mode";

    // 3. KHÁCH THUÊ & HỢP ĐỒNG (Tenant & Contract)
    /** ID khách thuê (tenantId) để xem hồ sơ chi tiết hoặc lịch sử lưu trú */
    public static final String EXTRA_TENANT_ID = "extra_tenant_id";

    /** Họ tên khách thuê để hiển thị nhanh khi chuyển màn / xác nhận */
    public static final String EXTRA_TENANT_NAME = "extra_tenant_name";

    /** Số điện thoại khách thuê để liên hệ nhanh hoặc tra cứu */
    public static final String EXTRA_TENANT_PHONE = "extra_tenant_phone";

    /** ID hợp đồng thuê (contractId) để gia hạn, kết thúc hoặc xem chi tiết hợp đồng */
    public static final String EXTRA_CONTRACT_ID = "extra_contract_id";

    // 4. ĐIỆN NƯỚC, HÓA ĐƠN & THANH TOÁN (Utility, Invoice, Payment)
    /** ID bản ghi chỉ số điện/nước (readingId) */
    public static final String EXTRA_READING_ID = "extra_reading_id";

    /** ID hóa đơn (invoiceId) — dùng khi mở chi tiết hóa đơn, xác nhận thu tiền hoặc chia sẻ Zalo */
    public static final String EXTRA_INVOICE_ID = "extra_invoice_id";

    /** ID giao dịch thanh toán (paymentId) khi xem chi tiết lịch sử thu tiền */
    public static final String EXTRA_PAYMENT_ID = "extra_payment_id";

    /** Tháng kỳ chốt sổ / hóa đơn (int, từ 1 đến 12) */
    public static final String EXTRA_MONTH = "extra_month";

    /** Năm kỳ chốt sổ / hóa đơn (int, ví dụ 2026) */
    public static final String EXTRA_YEAR = "extra_year";

    /** Chuỗi kỳ hóa đơn định dạng "MM/yyyy" (ví dụ "11/2026") */
    public static final String EXTRA_MONTH_YEAR = "extra_month_year";

    /** Trạng thái hóa đơn ("UNPAID" hoặc "PAID") dùng cho điều hướng cảnh báo / bộ lọc */
    public static final String EXTRA_INVOICE_STATUS = "extra_invoice_status";

    /** Tổng số tiền của hóa đơn hoặc khoản cần thanh toán (double, đơn vị VNĐ) */
    public static final String EXTRA_TOTAL_AMOUNT = "extra_total_amount";

    /** Phương thức thanh toán ("CASH" tiền mặt hoặc "BANK_TRANSFER" / chuyển khoản VietQR) */
    public static final String EXTRA_PAYMENT_METHOD = "extra_payment_method";

    // 5. SỰ CỐ & BẢO TRÌ (Maintenance / Incident)
    /** ID phiếu sự cố / bảo trì (maintenanceId) */
    public static final String EXTRA_MAINTENANCE_ID = "extra_maintenance_id";

    /** Loại khu vực xảy ra sự cố (ví dụ phòng riêng hoặc khu vực chung) */
    public static final String EXTRA_AREA_TYPE = "extra_area_type";

    /** Trạng thái phiếu sự cố (ví dụ đang xử lý, hoàn thành) để lọc danh sách */
    public static final String EXTRA_MAINTENANCE_STATUS = "extra_maintenance_status";

    /** Mức độ ưu tiên của sự cố ("LOW", "MEDIUM", "HIGH") */
    public static final String EXTRA_MAINTENANCE_PRIORITY = "extra_maintenance_priority";

    // 6. CẤU HÌNH GIÁ & BÁO CÁO (PricingConfig & Reports)
    /** ID cấu hình giá của tòa nhà (priceConfigId) */
    public static final String EXTRA_PRICE_CONFIG_ID = "extra_price_config_id";

    /** Loại báo cáo / thống kê cần mở hoặc hiển thị (doanh thu, thu-chi, công nợ, lợi nhuận) */
    public static final String EXTRA_REPORT_TYPE = "extra_report_type";

    /** Tên/mã màn hình nguồn gọi tới (giúp màn đích xử lý quay lại hoặc ẩn/hiện tùy ngữ cảnh) */
    public static final String EXTRA_SOURCE_SCREEN = "extra_source_screen";
}