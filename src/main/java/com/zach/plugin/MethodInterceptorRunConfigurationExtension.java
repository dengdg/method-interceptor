package com.zach.plugin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellij.execution.ExecutionException;
import com.intellij.execution.JavaRunConfigurationBase;
import com.intellij.execution.RunConfigurationExtension;
import com.intellij.execution.configurations.JavaParameters;
import com.intellij.execution.configurations.RunConfigurationBase;
import com.intellij.execution.configurations.RunnerSettings;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.application.PathManager;
import com.intellij.openapi.project.Project;
import com.zach.agent.AgentJarManager;
import com.zach.config.InterceptorConfig;
import com.zach.utils.NotifiyUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import static com.zach.agent.AgentJarManager.writeConfigsToTemp;

/**
 * Java的Run应用时的扩展
 *
 * @author zach_salt
 */
public class MethodInterceptorRunConfigurationExtension extends RunConfigurationExtension {


    @Override
    public <T extends RunConfigurationBase<?>> void updateJavaParameters(@NotNull T t, @NotNull JavaParameters javaParameters, @Nullable RunnerSettings runnerSettings) throws ExecutionException {

        String logDir = PathManager.getLogPath();
        System.out.println("LogDidr: " + logDir);

        // 通过Project获取项目的地址
        Project project = t.getProject();
        String basePath = project.getBasePath();
        System.out.println("Project Base Path: " + basePath);

        if (!(t instanceof JavaRunConfigurationBase)) {
            return;
        }

        try {
            String agent = AgentJarManager.ensureAgentJar();
            List<InterceptorConfig> configs = InterceptorConfigurableState.getSafeInstance(project).getConfigs();
            String jsonPath = AgentJarManager.writeConfigsToTemp(configs);
            if (agent != null && new java.io.File(agent).exists()) {
                javaParameters.getVMParametersList().add("-javaagent:" + agent + "=" + jsonPath);

                // 2. 添加远程调试参数（核心：让用户项目进程可被调试）
                // 配置说明：
                // - transport=dt_socket：使用Socket传输
                // - server=y：作为调试服务端
                // - suspend=y：进程启动时暂停，等待调试器连接（关键：确保Agent代码能被调试）
                // - address=5005：调试端口（可自定义，如5005、8000）
                // javaParameters.getVMParametersList().add(
                //         "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=5005"
                // );
                // JDK 9+兼容的调试参数
                javaParameters.getVMParametersList().add(
                        // "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=*:5005"
                        "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=*:8000"
                );
            }
        } catch (Exception e) {
            throw new ExecutionException(e);
        }
    }

    @Override
    public boolean isApplicableFor(@NotNull RunConfigurationBase<?> configuration) {
        return configuration instanceof JavaRunConfigurationBase;
    }


}
