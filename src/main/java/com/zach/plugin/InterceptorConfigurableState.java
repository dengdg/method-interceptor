package com.zach.plugin;

import com.intellij.openapi.components.*;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.util.xmlb.XmlSerializerUtil;
import com.intellij.util.xmlb.annotations.XCollection;
import com.zach.config.InterceptorConfig;
import com.zach.constants.Constans;
import lombok.Data;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * @author zach_salt
 */ // 声明状态存储（项目级别）
@State(
        name = "InterceptorConfigurableState",
        storages = {
                @Storage("method-interceptor-plugin.xml") // 存储在项目的.idea目录下
                // @Storage(Constans.CONFIG_FILE_NAME) // 存储在项目的.idea目录下
        }
)
@Service(Service.Level.PROJECT) // 项目级别的存储
public final class InterceptorConfigurableState implements PersistentStateComponent<InterceptorConfigurableState.State> {

    // 推荐使用IDE的日志框架
    private static final Logger LOG = Logger.getInstance(InterceptorConfigurableState.class);

    // 静态方法获取实例（项目级别服务）
    public static InterceptorConfigurableState getSafeInstance(Project project) {
        InterceptorConfigurableState settings = project.getService(InterceptorConfigurableState.class);
        return settings != null ? settings : new InterceptorConfigurableState();
    }

    /**
     * 状态信息
     */
    private final State myState = new State();

    // 实现接口：获取当前状态（保存时调用）
    @Override
    public @NotNull State getState() {
        LOG.info("保存配置状态，共" + myState.getSavedConfigs().size() + "条规则");
        // 返回新列表，避免外部修改原集合
        return myState;
    }


    @Data
    public static class State {
        @XCollection(elementTypes = InterceptorConfig.class, style = XCollection.Style.v2)
        private List<InterceptorConfig> savedConfigs = new CopyOnWriteArrayList<>();
    }

    // 实现接口：加载状态（启动/打开项目时调用）
    @Override
    public void loadState(@NotNull State state) {
        XmlSerializerUtil.copyBean(state, myState);
        LOG.info("loadState， 保存配置状态，共" + myState.getSavedConfigs().size() + "条规则");
        System.out.println(myState);
    }

    // ------------------- 新增便捷操作方法（可选）-------------------

    /**
     * 添加配置
     */
    public void addConfig(InterceptorConfig config) {
        myState.getSavedConfigs().add(config);
    }

    /**
     * 添加配置
     *
     * @param configs 配置信息列表
     */
    public void addConfigs(List<InterceptorConfig> configs) {
        myState.setSavedConfigs(configs);
    }

    /**
     * 删除配置
     */
    public void removeConfig(InterceptorConfig config) {
        myState.getSavedConfigs().remove(config);
    }

    /**
     * 获取所有配置（返回不可变列表，避免外部修改）
     */
    public List<InterceptorConfig> getConfigs() {
        return myState.getSavedConfigs();
    }
}