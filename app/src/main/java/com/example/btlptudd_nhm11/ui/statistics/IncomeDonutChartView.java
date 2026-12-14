package com.example.btlptudd_nhm11.ui.statistics;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.btlptudd_nhm11.R;

import java.util.Locale;

public class IncomeDonutChartView extends View {
    private double roomIncome; // tiền phòng
    private double utilityIncome; //tiền điện-nc
    private double serviceIncome; // tiền dvu
    private  double maintenanceCost; // tiền sửa chữa
    // vẽ cung tròn cho từng tp
    private final Paint roomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint utilityPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint servicePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint maintenancePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // chữ ở giữa tâm tròn
    private final Paint centerLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // hình CN bao quanh khung vòng cung (giớ hạn đg kính của vòng tròn)
    private final RectF arcRect = new RectF();

    public IncomeDonutChartView(Context context) {
        super(context);
        init(context);  // hàm cài đặt màu sắc, nét vẽ ... để cbi cho vẽ biểu đồ
    }
    // khi đọc file xml => gom toàn bộ các thuộc tính đã viết về biểu đồ và đóng gói vào attrs => chuyển lên view
    public IncomeDonutChartView(Context context, @Nullable AttributeSet attrs){
        super(context,attrs);
        init(context);
    }
    //khi áp dụng bộ giao mẫu (style)(nếu có )
    public IncomeDonutChartView(Context context, @Nullable AttributeSet attrs,int defStyleAttr){
        super(context,attrs,defStyleAttr);
        init(context);
    }

    private void init(Context context){
        float density = getResources().getDisplayMetrics().density;  // tỉ lệ màn hình
        float scaledDensity = getResources().getDisplayMetrics().scaledDensity; // dùng cho chữ
        float strokeWidth = 15f*density;  // độ dày vòng tròn (rỗng ruột)
        // các cung về số liệu
        roomPaint.setColor(ContextCompat.getColor(context, R.color.primary));
        roomPaint.setStyle(Paint.Style.STROKE); // chỉ vex vien dày 15dp k tô tâm
        roomPaint.setStrokeWidth(strokeWidth); // lấy độ dày viefn 15dp
        roomPaint.setStrokeCap(Paint.Cap.BUTT); // nằm giúp các cung trc sau nối vs nhau liền mạch k tách

        utilityPaint.setColor(ContextCompat.getColor(context,R.color.secondary));
        utilityPaint.setStyle(Paint.Style.STROKE);
        utilityPaint.setStrokeWidth(strokeWidth);
        utilityPaint.setStrokeCap(Paint.Cap.BUTT);

        servicePaint.setColor(ContextCompat.getColor(context,R.color.primary_container));
        servicePaint.setStyle(Paint.Style.STROKE);
        servicePaint.setStrokeWidth(strokeWidth);
        servicePaint.setStrokeCap(Paint.Cap.BUTT);

        maintenancePaint.setColor(ContextCompat.getColor(context,R.color.error));
        maintenancePaint.setStyle(Paint.Style.STROKE);
        maintenancePaint.setStrokeWidth(strokeWidth);
        // ch có so lieu
        emptyRingPaint.setColor(ContextCompat.getColor(context,R.color.text_muted));
        emptyRingPaint.setStyle(Paint.Style.STROKE);
        emptyRingPaint.setStrokeWidth(strokeWidth);
        // nhãn ở tâm tròn
        // text THỰC THU
        centerLabelPaint.setColor(ContextCompat.getColor(context,R.color.text_muted));
        centerLabelPaint.setTextAlign(Paint.Align.CENTER);
        centerLabelPaint.setTextSize(9.5f*scaledDensity);
        // gtri thực thu
        centerValuePaint.setTextSize(11.5f*scaledDensity);
        centerValuePaint.setTextAlign(Paint.Align.CENTER);
        centerValuePaint.setColor(ContextCompat.getColor(context,R.color.text_primary));
        centerValuePaint.setFakeBoldText(true); // in đậm
    }
    // cập nhật 3 khoản thu (>=0) và yc vẽ lại
    public void setIncomeBreakdown(double room, double utility, double service, double maintenance){
        this.roomIncome = Math.max(0.0,room);
        this.utilityIncome = Math.max(0.0,utility);
        this.serviceIncome = Math.max(0.0,service);
        this.maintenanceCost = Math.max(0.0,maintenance);
        invalidate();  // thông báo cho hệ thống  giao diện view cũ (do số liệu cũ) => yc xóa đi và vẽ lại
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width<=0 || height<=0) return;
        // tính khung hình vuông để vẽ hình tròn đều nằm trong
        float density = getResources().getDisplayMetrics().density;
        float pad = 12f*density;
        float size = Math.min(width,height) - pad*2f;
        float left = (width - size) / 2f;
        float top = (height - size) / 2f;
        arcRect.set(left,top,left+size,top+size);
        // tính tổng thực thu
        double totalIncome = roomIncome+utilityIncome+serviceIncome;
        // bắt đàu vẽ từ góc -90 độ
        float startAngle = -90f;
        if(totalIncome<=0){
            // ch có doanh thu => vẽ vòngtornonf khép kín 360
            canvas.drawArc(arcRect,0f,360f,false,emptyRingPaint); //sweepAngle: góc quét
        } else{
            // quy từng khoản thành góc quét trên tông 360, phần còn lại thì gán luôn cho  khỏan service
            float roomSweep = (float) (roomIncome*360.0/totalIncome);
            float utilSweep = (float) (utilityIncome*360.0/totalIncome);
            float serSweep = Math.max(0f,360f - roomSweep - utilSweep); // chặn cận dưới để gtri luôn >=0
            if(roomSweep>0f){
                // arc..: khung hình vuông giới hạn vòng tròn, start..:điểm bắt đầu vẽ, false kết hợp vs quy định viền k tô tâm => k nối vào trong tâm hình tròn , roomPaint: tô màu
                canvas.drawArc(arcRect,startAngle,roomSweep,false,roomPaint);
                startAngle+=roomSweep;
            }
            if(utilSweep>0f){
                canvas.drawArc(arcRect,startAngle,utilSweep,false,utilityPaint);
                startAngle+=utilSweep;
            }
            if(serSweep>0f){
                canvas.drawArc(arcRect,startAngle,serSweep,false,servicePaint);
            }
        }
        // vẽ cung nhỏ cho sửa chữa (nếu có)
        if(maintenanceCost>0){
            //tính base để có thể phân biệt đùng kích thc tỉ lệ là to hay bé (vd 2tr vs 20tr)
            double base = totalIncome>0 ? totalIncome: maintenanceCost; // lấy maincosst để tranh th total tháng đó là 0 chia góc quét bên dưới thì k đc
            float mainSweep = Math.max(12f,Math.min(45f,(float) (maintenanceCost*360.0/base)));
            canvas.drawArc(arcRect,-90f,mainSweep,false,maintenancePaint);
        }
        // vẽ nhãn ở giữa tâm
        float cx = width/2f;
        float cy = height/2f;
        canvas.drawText("THỰC THU",cx,cy-3f*density,centerLabelPaint);  //-3f là chuyển dịch dòng text lên trên 1 chút giữ khoảng cách hợp lí value bên dưới
        canvas.drawText(formatShortCurrency(totalIncome),cx,cy+11f*density,centerValuePaint);
    }
    private String formatShortCurrency(double amount) {
            if (amount >= 1_000_000_000d) {
                return String.format(Locale.getDefault(), "%.1fB đ", amount / 1_000_000_000d);
            }
            if (amount >= 1_000_000d) {
                return String.format(Locale.getDefault(), "%.1fM đ", amount / 1_000_000d);
            }
            if (amount >= 1_000d) {
                return String.format(Locale.getDefault(), "%.0fK đ", amount / 1_000d);
            }
            return String.format(Locale.getDefault(), "%.0f đ", amount);
        }
}
