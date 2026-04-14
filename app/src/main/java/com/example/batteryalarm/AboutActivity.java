package com.example.batteryalarm;

import android.os.Bundle;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.ImageView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.card.MaterialCardView;

public class AboutActivity extends AppCompatActivity {

    private ImageView ivAppIcon;
    private MaterialCardView cardAppInfo, cardFeatures, cardPermissions, cardTroubleshooting, cardContact;
    private Animation fadeInAnimation, zoomInAnimation, cardAnimation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        setupToolbar();
        initViews();
        loadAnimations();
        animateContent();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("About");
        }
        toolbar.setNavigationOnClickListener(v -> {
            finish();
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });
    }

    private void initViews() {
        ivAppIcon = findViewById(R.id.ivAppIcon);
        cardAppInfo = findViewById(R.id.cardAppInfo);
        cardFeatures = findViewById(R.id.cardFeatures);
        cardPermissions = findViewById(R.id.cardPermissions);
        cardTroubleshooting = findViewById(R.id.cardTroubleshooting);
        cardContact = findViewById(R.id.cardContact);
    }

    private void loadAnimations() {
        fadeInAnimation = AnimationUtils.loadAnimation(this, R.anim.fade_in);
        zoomInAnimation = AnimationUtils.loadAnimation(this, R.anim.zoom_in);
        cardAnimation = AnimationUtils.loadAnimation(this, R.anim.card_swipe_up);
    }

    private void animateContent() {
        // Animate app icon with zoom in
        if (ivAppIcon != null) {
            ivAppIcon.setAlpha(0f);
            ivAppIcon.setScaleX(0.5f);
            ivAppIcon.setScaleY(0.5f);
            ivAppIcon.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(500)
                    .setStartDelay(100)
                    .start();
        }

        // Animate cards sequentially
        MaterialCardView[] cards = {cardAppInfo, cardFeatures, cardPermissions, cardTroubleshooting, cardContact};
        long delay = 200;
        for (MaterialCardView card : cards) {
            if (card != null) {
                card.setAlpha(0f);
                card.setTranslationY(50f);
                card.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setDuration(400)
                        .setStartDelay(delay)
                        .start();
                delay += 150;
            }
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }
}