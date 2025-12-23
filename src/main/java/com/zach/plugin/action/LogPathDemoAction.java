package com.zach.plugin.action;

import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.application.PathManager;
import com.intellij.openapi.diagnostic.Logger;
import org.jetbrains.annotations.NotNull;

public class LogPathDemoAction extends AnAction {

    private static final Logger LOG = Logger.getInstance(LogPathDemoAction.class);

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        // 1. 获取IDE日志目录
        String logDir = PathManager.getLogPath();
        System.out.println("Log Dir: " + logDir);
        LOG.info("=== IDEA日志相关路径 ===");
        LOG.info("默认日志目录：" + logDir);

        // 2. 获取当前日志文件（idea.log）
        try {
            // File currentLogFile = LogFilesManager.getInstance().getCurrentLogFile();
            // LOG.info("当前日志文件路径：" + currentLogFile.getAbsolutePath());
            // LOG.info("日志文件是否存在：" + currentLogFile.exists());
        } catch (Exception ex) {
            LOG.error("获取当前日志文件失败", ex);
        }

        // 3. （可选）获取IDE系统目录（旧版兼容用）
        String systemDir = PathManager.getSystemPath();
        LOG.info("IDE系统目录：" + systemDir);
    }
}
