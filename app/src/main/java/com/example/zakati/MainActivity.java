package com.example.zakati;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import android.graphics.drawable.GradientDrawable;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.*;
import org.json.JSONObject;
import java.net.*;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final int green = Color.rgb(18,60,53);
    private final int mint = Color.rgb(226,242,234);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText moneyInput, goldInput;
    private TextView goldStatus, nisabText, statusText, dueText, paidText, remainingText, yearText;
    private LinearLayout recipients;
    private final ArrayList<Recipient> entries = new ArrayList<>();
    private SharedPreferences prefs;
    private double gramPrice = 0, money = 0, due = 0;
    private boolean hawl = false;

    static class Recipient {
        String name; double amount;
        Recipient(String n, double a) { name=n; amount=a; }
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(green);
        getWindow().setNavigationBarColor(green);
        prefs = getSharedPreferences("zakati", MODE_PRIVATE);
        buildUi();
        restore();
        fetchGold();
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.RIGHT); t.setTextDirection(View.TEXT_DIRECTION_RTL);
        return t;
    }
    private GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius); return d;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private void pad(View v, int p) { v.setPadding(p,p,p,p); }
    private EditText edit(String hint, boolean decimal) {
        EditText e = new EditText(this); e.setSingleLine(true); e.setHint(hint);
        e.setTextSize(16); e.setGravity(Gravity.RIGHT); e.setTextDirection(View.TEXT_DIRECTION_LTR);
        e.setInputType(decimal ? 8194 : 8194); e.setPadding(24,16,24,16);
        e.setBackground(bg(Color.WHITE,18)); return e;
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout root = column(); root.setPadding(22,20,22,28); root.setBackgroundColor(Color.rgb(247,250,248));
        scroll.addView(root); setContentView(scroll);

        LinearLayout hero = column(); hero.setPadding(24,24,24,24); hero.setBackground(bg(green,28));
        TextView title = text("زكاتي",28,Color.WHITE,true); title.setGravity(Gravity.CENTER);
        hero.addView(title);
        TextView sub = text("حاسبة زكاة المال",15,Color.rgb(211,232,220),false); sub.setGravity(Gravity.CENTER);
        hero.addView(sub);
        TextView goldLabel = text("سعر غرام الذهب عيار 24",14,Color.WHITE,true); goldLabel.setPadding(0,24,0,4); hero.addView(goldLabel);
        goldInput = edit("أدخل السعر يدوياً (درهم/غرام)", true); hero.addView(goldInput);
        goldInput.setTextColor(green);
        goldStatus = text("جارٍ جلب السعر المرجعي...",12,Color.rgb(211,232,220),false); goldStatus.setPadding(0,8,0,0); hero.addView(goldStatus);
        Button refresh = button("تحديث سعر الذهب", mint, green); refresh.setOnClickListener(v -> fetchGold()); hero.addView(refresh);
        root.addView(hero);

        addGap(root,18); root.addView(text("المبلغ المالي المتوفر (درهم)",17,green,true));
        moneyInput = edit("مثال: 150000", false); root.addView(moneyInput);
        yearText = text("هل مرّ حول هجري كامل على المال؟",16,green,true); yearText.setPadding(0,16,0,6); root.addView(yearText);
        Switch sw = new Switch(this); sw.setText("نعم، مرّ حول هجري كامل"); sw.setTextSize(15); sw.setTextColor(green);
        sw.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); sw.setOnCheckedChangeListener((v,c)->{hawl=c; calculate(); save();}); root.addView(sw);

        addGap(root,18);
        LinearLayout summary = column(); summary.setPadding(20,18,20,18); summary.setBackground(bg(mint,22));
        nisabText = text("النصاب: -- درهم",15,green,true); summary.addView(nisabText);
        statusText = text("أدخل المبلغ وسعر الذهب",15,green,true); statusText.setPadding(0,10,0,10); summary.addView(statusText);
        dueText = text("الزكاة الواجبة: 0.00 درهم",19,green,true); summary.addView(dueText);
        root.addView(summary);

        addGap(root,22); root.addView(text("المبالغ التي تم إخراجها",19,green,true));
        TextView note = text("سجّل اسم المستفيد والمبلغ المدفوع له. يمكنك إضافة أي عدد من المستفيدين.",12,Color.DKGRAY,false);
        note.setPadding(0,5,0,12); root.addView(note);
        recipients = column(); root.addView(recipients);
        Button add = button("+ إضافة مبلغ / مستفيد", green, Color.WHITE);
        add.setOnClickListener(v -> addRecipient("", "")); root.addView(add);

        addGap(root,18);
        LinearLayout result = column(); result.setPadding(20,20,20,20); result.setBackground(bg(green,22));
        paidText = text("مجموع المبالغ المخرجة: 0.00 درهم",14,Color.WHITE,true); result.addView(paidText);
        remainingText = text("المتبقي من الزكاة: 0.00 درهم",22,Color.WHITE,true); remainingText.setPadding(0,12,0,0); result.addView(remainingText);
        root.addView(result);
        addGap(root,12);
        TextView disclaimer = text("تنبيه: يعتمد النصاب هنا على 84 غراماً من الذهب عيار 24 وفق اختيارك. تحقّق من شروط الزكاة الشرعية وحولان الحول، واستشر جهة علمية موثوقة عند الحاجة. السعر المرجعي تقريبي وقد يختلف عن سعر البيع المحلي.",11,Color.GRAY,false);
        root.addView(disclaimer);

        TextWatcher watcher = new TextWatcher(){ public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){calculate();save();} public void afterTextChanged(Editable e){} };
        moneyInput.addTextChangedListener(watcher);
        goldInput.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){calculate();save();} public void afterTextChanged(Editable e){}});
        sw.setChecked(prefs.getBoolean("hawl",false));
    }

    private Button button(String label,int color,int fg) {
        Button b = new Button(this); b.setText(label); b.setTextColor(fg); b.setTextSize(14);
        b.setAllCaps(false); b.setBackground(bg(color,18)); b.setPadding(16,8,16,8); return b;
    }
    private void addGap(LinearLayout l,int h){ View v=new View(this); l.addView(v,new LinearLayout.LayoutParams(1,h)); }

    private void addRecipient(String name, String amount) {
        LinearLayout card = column(); card.setPadding(12,12,12,12); card.setBackground(bg(Color.WHITE,18));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1,-2); cp.bottomMargin=12; recipients.addView(card,cp);
        LinearLayout r = row();
        EditText n = edit("اسم الجهة / المستفيد",false); n.setText(name);
        EditText a = edit("المبلغ (درهم)",true); a.setText(amount);
        r.addView(n,new LinearLayout.LayoutParams(0,-2,1.2f));
        View gap = new View(this); r.addView(gap,new LinearLayout.LayoutParams(8,1));
        r.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        Button del = button("حذف",Color.rgb(255,235,235),Color.rgb(160,35,35));
        r.addView(del,new LinearLayout.LayoutParams(-2,-2));
        card.addView(r);
        TextWatcher w = new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){} public void onTextChanged(CharSequence s,int st,int before,int count){calculate();save();} public void afterTextChanged(Editable e){}};
        n.addTextChangedListener(w); a.addTextChangedListener(w);
        del.setOnClickListener(v->{recipients.removeView(card); calculate(); save();});
        calculate();
    }

    private double num(EditText e) {
        try { return Double.parseDouble(e.getText().toString().replace(",","").trim()); } catch(Exception ex){return 0;}
    }
    private double totalPaid() {
        double total=0;
        for(int i=0;i<recipients.getChildCount();i++){
            LinearLayout card=(LinearLayout)recipients.getChildAt(i);
            LinearLayout r=(LinearLayout)card.getChildAt(0);
            EditText a=(EditText)r.getChildAt(2);
            total+=num(a);
        }
        return total;
    }
    private void calculate() {
        if(moneyInput==null || goldInput==null || recipients==null) return;
        money=num(moneyInput); gramPrice=num(goldInput);
        double nisab=gramPrice*84;
        boolean reached=nisab>0 && money>=nisab;
        due=(reached && hawl)? money*0.025 : 0;
        double paid=totalPaid(), remaining=Math.max(0,due-paid);
        nisabText.setText(String.format(Locale.US,"النصاب (84 غراماً): %,.2f درهم",nisab));
        if(gramPrice<=0) statusText.setText("أدخل سعر الذهب أو حدّثه أولاً");
        else if(!reached) statusText.setText("لم يبلغ المال النصاب بعد");
        else if(!hawl) statusText.setText("بلغ المال النصاب، وينتظر اكتمال الحول الهجري");
        else statusText.setText("بلغ المال النصاب واكتمل الحول الهجري");
        dueText.setText(String.format(Locale.US,"الزكاة الواجبة: %,.2f درهم",due));
        paidText.setText(String.format(Locale.US,"مجموع المبالغ المخرجة: %,.2f درهم",paid));
        remainingText.setText(String.format(Locale.US,"المتبقي من الزكاة: %,.2f درهم",remaining));
    }

    private void fetchGold() {
        goldStatus.setText("جارٍ تحديث السعر المرجعي...");
        executor.execute(() -> {
            try {
                // Gold API reports XAU price in USD per troy ounce.
                JSONObject gold = getJson("https://api.gold-api.com/price/XAU");
                double usdPerOunce = gold.getDouble("price");
                String sourceUpdatedAt = gold.optString("updatedAt", "غير متاح");
                JSONObject fx = getJson("https://api.frankfurter.dev/v1/latest?base=USD&symbols=MAD");
                double madPerUsd = fx.getJSONObject("rates").getDouble("MAD");
                double perGram = usdPerOunce * madPerUsd / 31.1034768;
                runOnUiThread(() -> {
                    gramPrice=perGram;
                    goldInput.setText(String.format(Locale.US,"%.2f",perGram));
                    goldStatus.setText("آخر تحديث من المصدر (UTC): " + sourceUpdatedAt + " • سعر مرجعي");
                    prefs.edit().putString("gold",String.format(Locale.US,"%.2f",perGram)).apply();
                });
            } catch(Exception e) {
                runOnUiThread(() -> {
                    String old=prefs.getString("gold","");
                    if(!old.isEmpty() && goldInput.getText().length()==0) goldInput.setText(old);
                    goldStatus.setText("تعذر التحديث. يمكنك إدخال السعر يدوياً أو استعمال آخر سعر محفوظ.");
                });
            }
        });
    }
    private JSONObject getJson(String urlStr) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(urlStr).openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(12000); c.setRequestProperty("User-Agent","ZakatiAndroid/1.0");
        try {
            InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[4096]; int n; while((n=in.read(buf))!=-1) out.write(buf,0,n);
            return new JSONObject(out.toString("UTF-8"));
        } finally { c.disconnect(); }
    }
    private void save() {
        if(prefs==null || moneyInput==null) return;
        StringBuilder sb=new StringBuilder();
        for(int i=0;i<recipients.getChildCount();i++){
            LinearLayout card=(LinearLayout)recipients.getChildAt(i); LinearLayout r=(LinearLayout)card.getChildAt(0);
            EditText n=(EditText)r.getChildAt(0), a=(EditText)r.getChildAt(2);
            if(sb.length()>0) sb.append("\n");
            sb.append(n.getText().toString().replace("|"," ")).append("|").append(a.getText().toString());
        }
        prefs.edit().putString("money",moneyInput.getText().toString())
            .putString("gold",goldInput.getText().toString()).putString("entries",sb.toString())
            .putBoolean("hawl",hawl).apply();
    }
    private void restore() {
        moneyInput.setText(prefs.getString("money",""));
        String g=prefs.getString("gold","");
        if(!g.isEmpty()) goldInput.setText(g);
        String raw=prefs.getString("entries","");
        if(!raw.isEmpty()) for(String line:raw.split("\n")) {
            String[] p=line.split("\\|",-1); if(p.length==2) addRecipient(p[0],p[1]);
        }
        calculate();
    }
    @Override protected void onDestroy(){super.onDestroy();executor.shutdownNow();}
}
