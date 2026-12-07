package com.matejdr.brightcoveimaplayer.util;

import android.app.Dialog;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.RelativeLayout;

import com.brightcove.player.event.Event;
import com.brightcove.player.event.EventType;
import com.brightcove.player.mediacontroller.BrightcoveMediaController;
import com.brightcove.player.view.BrightcoveExoPlayerVideoView;
import com.facebook.react.uimanager.ThemedReactContext;
import com.matejdr.brightcoveimaplayer.BrightcovePiPManagerProxy;
import com.matejdr.brightcoveimaplayer.R;

public class FullScreenHandler implements PiPModeChangedListener {
  // This TTF font is included in the Brightcove SDK.
  public static final String FONT_AWESOME = "fontawesome-webfont.ttf";

  private ThemedReactContext context;
  private BrightcoveExoPlayerVideoView playerVideoView;
  private RelativeLayout brightcovePlayerView;

  private boolean mExoPlayerFullscreen = false;
  private Dialog mFullScreenDialog;
  private Button fullScreenButton;
  private final int controlBarCreatedListener;

  public FullScreenHandler(ThemedReactContext context, BrightcoveExoPlayerVideoView playerVideoView, RelativeLayout brightcovePlayerView) {
    this.context = context;
    this.playerVideoView = playerVideoView;
    this.brightcovePlayerView = brightcovePlayerView;
    // PiP and configuration changes can inflate a new control bar on the same player.
    controlBarCreatedListener = playerVideoView.getEventEmitter().on(
      BrightcoveMediaController.CONTROL_BAR_CREATED,
      event -> initButtons((View) event.properties.get(Event.BRIGHTCOVE_CONTROL_BAR))
    );
    this.initFullscreenDialog();
    BrightcovePiPManagerProxy.getInstance().addPiPModeChangedListener(this);
  }

  @Override
  public void onPiPModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
    if (isInPictureInPictureMode) {
      openFullscreenDialog();
    } else {
      closeFullscreenDialog();
    }
  }

  public void cleanup() {
    playerVideoView.getEventEmitter().off(BrightcoveMediaController.CONTROL_BAR_CREATED, controlBarCreatedListener);
    BrightcovePiPManagerProxy.getInstance().removePiPModeChangedListener(this);
  }

  public BrightcoveMediaController initMediaController(final BrightcoveExoPlayerVideoView brightcoveVideoView, boolean isAds) {
    BrightcoveMediaController mediaController;

    if (isAds) {
      mediaController = new BrightcoveMediaController(brightcoveVideoView, R.layout.default_ssai_ad_media_controller);
    } else if (BrightcoveMediaController.checkTvMode(context)) {
      // Use this method to verify if we're running in Android TV
      mediaController = new BrightcoveMediaController(brightcoveVideoView, R.layout.nzh_tv_media_controller);
    } else {
      mediaController = new BrightcoveMediaController(brightcoveVideoView, R.layout.nzh_media_controller);
    }
    brightcoveVideoView.setMediaController(mediaController);
    return mediaController;
  }

  private void initButtons(View controlBar) {
    Typeface font = Typeface.createFromAsset(context.getAssets(), FONT_AWESOME);
    fullScreenButton = controlBar.findViewById(R.id.full_screen_custom);

    if (fullScreenButton != null) {
      fullScreenButton.setTypeface(font);
      fullScreenButton.setText(mExoPlayerFullscreen
        ? R.string.nzh_brightcove_controls_exit_full_screen
        : R.string.nzh_brightcove_controls_enter_full_screen);
      fullScreenButton.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          if (!mExoPlayerFullscreen) {
            openFullscreenDialog();
          } else {
            closeFullscreenDialog();
          }
        }
      });
    }

    final Button rewind = controlBar.findViewById(R.id.rewind_custom);
    if (rewind != null) {
      rewind.setTypeface(font);
      rewind.setOnClickListener(new View.OnClickListener() {
        @Override
        public void onClick(View v) {
          playerVideoView.seekTo(0);
        }
      });
    }
  }

  private void initFullscreenDialog() {
    mFullScreenDialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen) {
      @Override
      public void onBackPressed() {
        if (mExoPlayerFullscreen) {
          closeFullscreenDialog();
        }
        super.onBackPressed();
      }
    };

    Window window = mFullScreenDialog.getWindow();
    if (window != null) {
      window.getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
          | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
      );

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        WindowManager.LayoutParams lp = window.getAttributes();
        lp.layoutInDisplayCutoutMode =
          WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        window.setAttributes(lp);
      }

      window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS);
      window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
      window.setStatusBarColor(Color.BLACK);

       window.setNavigationBarColor(Color.BLACK);
    }

    mFullScreenDialog.dismiss();
  }

  public void openFullscreenDialog() {
    if (mExoPlayerFullscreen) return;
    boolean isPlaying = playerVideoView.isPlaying();
    ((ViewGroup) playerVideoView.getParent()).removeView(playerVideoView);
    mFullScreenDialog.addContentView(playerVideoView, new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    if (fullScreenButton != null) {
      fullScreenButton.setText(R.string.nzh_brightcove_controls_exit_full_screen);
    }
    mExoPlayerFullscreen = true;
    mFullScreenDialog.show();
    playerVideoView.getEventEmitter().emit(EventType.ENTER_FULL_SCREEN);
    if (isPlaying) {
      playerVideoView.start();
    }
  }

  public void closeFullscreenDialog() {
    if (!mExoPlayerFullscreen) return;
    boolean isPlaying = playerVideoView.isPlaying();
    ((ViewGroup) playerVideoView.getParent()).removeView(playerVideoView);
    brightcovePlayerView.addView(playerVideoView);
    playerVideoView.setLayoutParams(new RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.MATCH_PARENT, RelativeLayout.LayoutParams.MATCH_PARENT));
    if (fullScreenButton != null) {
      fullScreenButton.setText(R.string.nzh_brightcove_controls_enter_full_screen);
    }
    mExoPlayerFullscreen = false;
    mFullScreenDialog.dismiss();
    final BrightcoveMediaController mediaController = this.playerVideoView.getBrightcoveMediaController();
    mediaController.show();
    playerVideoView.getEventEmitter().emit(EventType.EXIT_FULL_SCREEN);
    brightcovePlayerView.requestLayout();
    playerVideoView.requestLayout();
    if (isPlaying) {
      playerVideoView.start();
    }
  }
}
