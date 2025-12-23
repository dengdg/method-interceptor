package com.zach.utils;

import com.intellij.notification.*;
import com.intellij.openapi.project.Project;

/**
 * 通知工具类
 */
public final class NotifiyUtils {

    public static final String NOTIFICATION_GROUP = "MyPluginNotificationGroup";

    public static NotificationGroup getNotificationGroup() {
        // 获取/创建通知组（若不存在则创建）
        // 参数1：组ID（全局唯一，建议用插件包名+组名）；参数2：展示位置（默认气球+事件日志）
        return NotificationGroupManager.getInstance()
                .getNotificationGroup(NOTIFICATION_GROUP);
    }


    // 发布通知的工具方法
    public static void showNotification(Project project, String title, String content, NotificationType type) {
        Notification notification = getNotificationGroup().createNotification(title, content, type);
        Notifications.Bus.notify(notification, project);
    }
}
