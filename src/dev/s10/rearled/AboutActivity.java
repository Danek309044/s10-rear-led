package dev.s10.rearled;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class AboutActivity extends Activity {

    private static final String GITHUB_URL = "https://github.com/Danek309044/s10-rear-led";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        OneUiKit.CollapsingScaffold scaffold = new OneUiKit.CollapsingScaffold(this, "About Rear LED", true);
        LinearLayout content = scaffold.content;

        // App icon + version hero card
        LinearLayout heroCard = OneUiKit.makeCard(this);
        heroCard.setGravity(Gravity.CENTER_HORIZONTAL);
        heroCard.setPadding(OneUiKit.dp(this, 24), OneUiKit.dp(this, 28), OneUiKit.dp(this, 24), OneUiKit.dp(this, 24));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.mipmap.ic_launcher);
        int iconSz = OneUiKit.dp(this, 76);
        icon.setLayoutParams(new LinearLayout.LayoutParams(iconSz, iconSz));
        heroCard.addView(icon);

        TextView name = new TextView(this);
        name.setText("Rear LED");
        name.setTextColor(OneUiKit.textPrimary(this));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setPadding(0, OneUiKit.dp(this, 14), 0, OneUiKit.dp(this, 4));
        heroCard.addView(name);

        TextView ver = new TextView(this);
        ver.setText("Version 1.2.1");
        ver.setTextColor(OneUiKit.textSub(this));
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        heroCard.addView(ver);

        TextView hw = new TextView(this);
        hw.setText("MAX86915 Optical RGB + IR Controller\nSamsung Galaxy S10 • MIT License");
        hw.setTextColor(OneUiKit.textSub(this));
        hw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        hw.setGravity(Gravity.CENTER);
        hw.setPadding(0, OneUiKit.dp(this, 12), 0, 0);
        heroCard.addView(hw);

        content.addView(heroCard);

        // GitHub link card
        LinearLayout linksCard = OneUiKit.makeCard(this);

        LinearLayout ghRow = new LinearLayout(this);
        ghRow.setOrientation(LinearLayout.HORIZONTAL);
        ghRow.setGravity(Gravity.CENTER_VERTICAL);
        ghRow.setBackground(OneUiKit.ripple(this, null, 26));
        ghRow.setPadding(OneUiKit.dp(this, 22), OneUiKit.dp(this, 16), OneUiKit.dp(this, 20), OneUiKit.dp(this, 16));

        LinearLayout ghCol = new LinearLayout(this);
        ghCol.setOrientation(LinearLayout.VERTICAL);
        ghCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView ghTitle = new TextView(this);
        ghTitle.setText("GitHub project");
        ghTitle.setTextColor(OneUiKit.textPrimary(this));
        ghTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        ghCol.addView(ghTitle);

        TextView ghSub = new TextView(this);
        ghSub.setText("github.com/Danek309044/s10-rear-led");
        ghSub.setTextColor(OneUiKit.blue(this));
        ghSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        ghSub.setPadding(0, OneUiKit.dp(this, 2), 0, 0);
        ghCol.addView(ghSub);
        ghRow.addView(ghCol);

        TextView chev = new TextView(this);
        chev.setText("›");
        chev.setTextColor(OneUiKit.textSub(this));
        chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        ghRow.addView(chev);

        ghRow.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_URL))));
        linksCard.addView(ghRow);
        content.addView(linksCard);

        setContentView(scaffold.root);
    }
}
