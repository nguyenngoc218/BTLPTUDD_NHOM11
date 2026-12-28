package com.example.btlptudd_nhm11.ui.statistics;

import static com.cloudinary.android.MediaManager.init;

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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

//BIỂU ĐỒ CỘT
public class RevenueBarChartView extends View {
    // lớp dữ liệu cho mỗi 1 cột
    public static class BarItem{
        public final String label; // nhãn cột
        public final double value; // gtri doanh thu
        public final boolean highlighted; // lm nôt bật cột
        // tạo cột ms, value>=0 để k vẽ cột âm
        public BarItem(String label,double value, boolean highlighted){
            this.label=label;
            this.value=Math.max(0.0,value);
            this.highlighted=highlighted;
        }
    }
    // ds cột dlieu cần vẽ
    private final List<BarItem> items = new ArrayList<>();
    // cấu hình mầu sắc, nét vẽ, kích thước chữ , lề
    private final Paint barNormalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
// dùng lại để vẽ cột k cần tạo đối tượng ms ltuc
    private final RectF barRect = new RectF();

    public RevenueBarChartView(Context context) {
        super(context);
        init(context);
    }
    //attrs chứa toàn bộ các thuoc tính trong XML
    public RevenueBarChartView(Context context, @Nullable AttributeSet attrs){
        super(context,attrs);
        init(context);
    }
    //tham chiếu đến style or theme
    public RevenueBarChartView(Context context,@Nullable AttributeSet attrs,int defStyleAttr){
        super(context,attrs,defStyleAttr);
        init(context);
    }
    private void  init(Context context){
        // lấy hệ sống tỷ lệ màn hình đổi từ dp => px (vì công cụ vẽ chỉ hiểu dvi pixel)
        float density = getResources().getDisplayMetrics().density;
        // sp => px; dùng cho chữ
        float scaledDensity = getResources().getDisplayMetrics().scaledDensity;
        // màu cột
        // cột thg
        barNormalPaint.setColor(ContextCompat.getColor(context, R.color.secondary));
        barNormalPaint.setStyle(Paint.Style.FILL); // tô đặc
        // cột đc hightlight
        barHighlightPaint.setColor(ContextCompat.getColor(context,R.color.primary));
        barHighlightPaint.setStyle(Paint.Style.FILL);
// Màu và độ dày đường kẻ lưới tham chiếu ngang
        gridPaint.setColor(ContextCompat.getColor(context,R.color.surface_tertiary));
        gridPaint.setStrokeWidth(Math.max(1f,density));
        gridPaint.setStyle(Paint.Style.STROKE);
        // kiểu chữ cho nhãn dưới mỗi cột
        labelPaint.setColor(ContextCompat.getColor(context,R.color.text_secondary));
        labelPaint.setTextSize(11f * scaledDensity);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        // kiểu chữ khi biểu đồ ch có dlieu
        emptyPaint.setColor(ContextCompat.getColor(context,R.color.text_muted));
        emptyPaint.setTextSize(12f * scaledDensity);
        emptyPaint.setTextAlign(Paint.Align.CENTER);
        // kểu chữ cho gtri các cột
        valuePaint.setColor(ContextCompat.getColor(context, R.color.text_primary));
        valuePaint.setTextSize(14f * scaledDensity);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setFakeBoldText(true);
    }
    // cập nhật ds cột ms
    public void setData(List<BarItem> newItem){
        items.clear();
        if(newItem != null){
            items.addAll(newItem);
        }
        invalidate(); // gọi đ yc view vẽ lại trên màn hình
    }
    // Phương thức chính vẽ lưới ngang, các cột bo góc, nhãn giá trị và nhãn trục dưới lên Canvas

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        // lấy kích thc htai của view
        int width = getWidth();
        int height = getHeight();
        if(width<=0 || height<=0) return;
        // nếu ch có dữ liệu thì thông báo dừng
        if(items.isEmpty()) {
            canvas.drawText("Chưa có dữ liệu biểu đồ",width/2f, height/2f,emptyPaint); // tại chính giữa
            return;
        }
        // tìm gtri lớn nhất để chuẩn hóa chiều cao cho phù hợp
        double maxVal = 0.0;
        for(BarItem item: items){
            if(item.value > maxVal){
                maxVal=item.value;
            }
        }
        // tính taosn vùng vẽ biểu đồ sau khi trừ lề trên-dưới-ngang
        float density = getResources().getDisplayMetrics().density;
        float topPadding = 28f * density;
        float bottomPadding = 24f * density;
        float horizontalPadding = 8f * density;
        float chartTop = topPadding;  // dùng cho vt doanh thu ;xđ toọa độ Y biên trên cùng (cột cao nhâts có thể) (
        float chartBottom = height - bottomPadding; //cho nhãn tháng - quý....; tọa độ Y đg trục đáy
        float chartHeight = Math.max(1f,chartBottom - chartTop); // vẽ thân cột ,chiều cao cột thực tế

        // vẽ 3 đg kẻ ngang tham chiếu 0-50-100
        for(int i = 0;i <= 2;i++){
            float y = chartTop + (chartHeight*i/2f);
            canvas.drawLine(horizontalPadding,y,width-horizontalPadding,y,gridPaint);
        }
        // chia dều chiều rộng có thể có
        int count = items.size();
        // tính chiều r thực tế
        float useableWidth = Math.max(1f,width-horizontalPadding*2);
        // chia đều cho số cột
        float slotWidth = useableWidth/count;
        float barWidth = useableWidth/count; // tình bề rộng thực tế của cột
        float cornerRadius = 6f*density;

        // duyệt từng cột để tính tọa độ, vẽ bo góc, gtri phía trên và nhãn
        for (int i=0;i<count;i++){
            BarItem item = items.get(i);
            // tính tọa độ X chính giuawx ô thứ i (lề trái+ i ô trc đó+ nửa ô htai)
            float centerX = horizontalPadding + slotWidth *i+ slotWidth*0.5f;
            // tính tỉ lệ chiều cao cột htai so với cot cao nhat
            float ratio = maxVal > 0 ? (float) (item.value/maxVal) : 0f;
            // đổi sang pixel (có doanh thu thì cho cao tối thiểu là 4dp, nếu các gtri đều = 0 thì cho lad 2dp)
            float barHeight = maxVal>0 ? Math.max(4f*density,ratio*chartHeight):2f*density;
            // tính tọa độ Y
            float barTop = chartBottom - barHeight;

            // thiết laappj các cạnh trên-dưới-trái=phải của cột
            barRect.set(
                    centerX-barWidth/2f, //cạnh trái từ tâm lùi sangtrasi nửa bề rộng cột
                    barTop, //trên
                    centerX+barWidth/2f, // Phải
                    chartBottom // dưới (trùng đg trục đáy)
            );
            // check nếu là cờ highlight thì đổi màu
            Paint painToUse = item.highlighted ? barHighlightPaint : barNormalPaint;
            // Vẽ thân cột dạng hình chữ nhật bo góc (cornerRadius) lên Canvas bằng bút đã chọn
            canvas.drawRoundRect(barRect,cornerRadius,cornerRadius,painToUse);

            // Chỉ in con số doanh thu rút gọn khi giá trị > 0 (cách đỉnh cột 4dp để không dính vào cột)
            if(item.value > 0){
                canvas.drawText(formatCompactAmount(item.value),centerX,barTop-4f*density,valuePaint);
            }
            // In tên nhãn cột (ví dụ: T1, T2...) ở sát mép dưới cùng của View (cách đáy 6dp)
            canvas.drawText(item.label,centerX,height-6f*density,labelPaint);
        }
    }
    // Rút gọn số tiền lớn thành dạng B (tỷ), M (triệu), K (nghìn) hoặc số nguyên để hiển thị gọn trên đầu cột
    private String formatCompactAmount(double value) {
        if(value >= 1_000_000_000d){
            return String.format(Locale.getDefault(),"%.1fB",value/1_000_000_000d);
        }
        if(value >= 1_000_000d){
            return String.format(Locale.getDefault(),"%.1fM",value/1_000_000d);
        }
        if(value >= 1_000d){
            return String.format(Locale.getDefault(),"%.0fK",value/1_000d);
        }
        return String.format(Locale.getDefault(),"%.0f",value);
    }
}
