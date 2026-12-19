package com.example.budgetapp;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;

import com.example.budgetapp.service.AccessibilityGuardWorker;
import com.example.budgetapp.util.ShizukuManager;

import rikka.shizuku.Shizuku;

public class MyApplication extends Application {

    // 全局静态变量，记录当前是否已经解锁过
    public static volatile boolean isUnlocked = false;

    private final Shizuku.OnBinderReceivedListener binderReceivedListener = () -> {
        if (ShizukuManager.hasShizukuPermission()) {
            ShizukuManager.grantBackgroundKeepAlive(this);
            if (!ShizukuManager.isAccessibilityRunning(this)) {
                ShizukuManager.enableAccessibilityService(this);
            }
        }
    };

    private final Shizuku.OnRequestPermissionResultListener permissionResultListener = (requestCode, grantResult) -> {
        if (grantResult == PackageManager.PERMISSION_GRANTED) {
            ShizukuManager.grantBackgroundKeepAlive(this);
            ShizukuManager.enableAccessibilityService(this);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();

        // 0. 启动全局应用日志采集与崩溃捕获
        com.example.budgetapp.util.AutoTrackLogManager.init(this);
        // 清理旧版字体残留与半成品下载，并修复已下载字体的 loca 标记
        com.example.budgetapp.database.AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                com.example.budgetapp.ui.appearance.AppFonts.INSTANCE.clearPartials(this);
                com.example.budgetapp.ui.appearance.AppFonts.INSTANCE.repairSerif(this);
                com.example.budgetapp.ui.appearance.AppFonts.INSTANCE.cleanupLegacyNoto(this);
            } catch (Throwable ignored) {
            }
        });
        com.example.budgetapp.util.ThemeConfig.ensureMiuixMode(this);
        try {
            com.example.budgetapp.ui.appearance.TallyAppearance ap =
                    com.example.budgetapp.ui.appearance.TallyAppearanceStore.INSTANCE.load(this);
            com.example.budgetapp.PredictiveBack.INSTANCE.apply(getApplicationInfo(), ap.getPredictiveBackEnabled());
        } catch (Throwable ignored) {
        }

        // 1. 注册 Shizuku 事件监听
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener);
        Shizuku.addRequestPermissionResultListener(permissionResultListener);

        // 2. 启动守护 Worker
        AccessibilityGuardWorker.startPeriodicWork(this);

        // 3. 向量分类模型预热 + 消费上次遗留的学习队列
        try {
            if (com.example.budgetapp.vector.VectorConfig.isEnabled(this)) {
                com.example.budgetapp.vector.BgeEmbedder.get(this).warmUpAsync();
                com.example.budgetapp.vector.VectorLearningQueue.get(this).resumePending();
            }
        } catch (Throwable ignored) {
        }

        // 监听系统锁屏广播（息屏时重置解锁状态，由 MainActivity Compose AppLockOverlay 统一拦截）
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        registerReceiver(new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                    isUnlocked = false;
                }
            }
        }, filter);

        // 检查是否有活期理财资产，自动安排每日计息闹钟
        com.example.budgetapp.database.AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                java.util.List<com.example.budgetapp.database.AssetAccount> deposits =
                        com.example.budgetapp.database.AppDatabase.getDatabase(this)
                                .assetAccountDao().getCurrentDepositAssetsSync();
                if (deposits != null && !deposits.isEmpty()) {
                    for (com.example.budgetapp.database.AssetAccount a : deposits) {
                        if (a.interestRate > 0) {
                            com.example.budgetapp.service.DailyInterestService.scheduleAlarm(this);
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        });

        // 初始化周期记账 WorkManager 定时任务
        scheduleRecurringTransactionWorker();
    }

    private void scheduleRecurringTransactionWorker() {
        try {
            androidx.work.Constraints constraints = new androidx.work.Constraints.Builder()
                    .setRequiresBatteryNotLow(false)
                    .build();

            androidx.work.PeriodicWorkRequest workRequest =
                    new androidx.work.PeriodicWorkRequest.Builder(
                            com.example.budgetapp.service.RecurringTransactionWorker.class,
                            1, java.util.concurrent.TimeUnit.HOURS)
                            .setConstraints(constraints)
                            .build();

            androidx.work.WorkManager.getInstance(this)
                    .enqueueUniquePeriodicWork(
                            "RecurringTransactionWorker",
                            androidx.work.ExistingPeriodicWorkPolicy.KEEP,
                            workRequest);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
