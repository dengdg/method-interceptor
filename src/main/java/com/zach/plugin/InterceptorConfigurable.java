package com.zach.plugin;

import com.intellij.openapi.options.SearchableConfigurable;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.NlsContexts;
import com.zach.ui.InterceptorConfigPanel;
import org.jetbrains.annotations.NonNls;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;

public class InterceptorConfigurable implements SearchableConfigurable {

    private final Project project;

    private InterceptorConfigPanel configPanel;

    public InterceptorConfigurable(Project project) {
        this.project = project;
    }

    @Override
    public void reset() {

    }

    @Override
    public @NlsContexts.ConfigurableName String getDisplayName() {
        return "Java 方法拦截与 Mock";
    }

    @Override
    public @Nullable JComponent createComponent() {
        configPanel = new InterceptorConfigPanel();
        // 加载已保存的配置
        configPanel.setConfigs(getState().getConfigs());
        return configPanel;
    }

    @Override
    public boolean isModified() {
        return configPanel != null && !configPanel.getConfigs().equals(getState().getConfigs());
    }

    @Override
    public void apply() {
        if (configPanel != null) {
            getState().addConfigs(configPanel.getConfigs());
        }
    }

    // region idea的默认状态存储
    public InterceptorConfigurableState getState() {
        return InterceptorConfigurableState.getSafeInstance(project);
    }
    // endregion

    // public InterceptorConfigurableStateCustomStorage getState() {
    //     return InterceptorConfigurableStateCustomStorage.getSafeInstance(project);
    // }

    @Override
    public @NotNull @NonNls String getId() {
        return "com.zach.method-interceptor-plugin";
    }
}
