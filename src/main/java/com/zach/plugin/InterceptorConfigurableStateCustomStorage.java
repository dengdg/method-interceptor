package com.zach.plugin;

import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.util.xmlb.XmlSerializerUtil;
import com.intellij.util.xmlb.annotations.XCollection;
import com.zach.config.InterceptorConfig;
import com.zach.store.IStorage;
import com.zach.store.impl.YmlStorage;
import lombok.Data;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// 声明状态存储（项目级别）
// region 不使用自动存储配置的相关注解， 直接手动管理存储的配置信息
// @State(
//         name = "InterceptorConfigurableState",
//         storages = {
//                 @Storage("method-interceptor-plugin.xml") // 存储在项目的.idea目录下
//         }
// )
// endregion
// @Service(Service.Level.PROJECT) // 项目级别的存储
public final class InterceptorConfigurableStateCustomStorage implements PersistentStateComponent<InterceptorConfigurableStateCustomStorage.State> {

    // 推荐使用IDE的日志框架
    private static final Logger LOG = Logger.getInstance(InterceptorConfigurableStateCustomStorage.class);

    // 自定义配置文件名称
    private static final String CONFIG_FILE_NAME = "method-interceptor-plugin.yml";

    // 可以自定义根目录（这里示例：项目根目录下的 .plugin 文件夹）
    private static final String CUSTOM_DIR = "method-interceptor-plugin";

    // 当前项目的自定义存储路径
    private final Path customConfigPath;

    private final Project project;

    private final IStorage<State> iStorage;


    private final State myState = new State();

    public InterceptorConfigurableStateCustomStorage(Project project) {

        this.project = project;

        // 1. 获取项目根目录路径
        String projectPath = project.getBasePath() != null ? project.getBasePath() : System.getProperty("user.dir");
        // 2. 构建自定义目录路径（项目根目录/.plugin）
        Path customDirPath = Paths.get(projectPath, CUSTOM_DIR);
        // 3. 确保自定义目录存在（不存在则创建）
        try {
            Files.createDirectories(customDirPath);
        } catch (IOException e) {
            LOG.error("创建自定义配置目录失败", e);
        }
        // 4. 构建最终的配置文件路径
        this.customConfigPath = customDirPath.resolve(CONFIG_FILE_NAME);

        iStorage = new YmlStorage<>(State.class);

        // 5. 初始化时加载自定义路径的配置
        loadCustomState();


    }

    // 手动加载自定义路径的配置
    private void loadCustomState() {
        File configFile = customConfigPath.toFile();
        if (configFile.exists() && configFile.canRead()) {
            // try {
            //     // 使用XmlSerializer反序列化配置文件
            //     // State loadedState = XmlSerializer.deserialize(configFile, State.class);
            //
            //     if (loadedState != null) {
            //         XmlSerializerUtil.copyBean(loadedState, myState);
            //         LOG.info("从自定义路径加载配置成功：" + customConfigPath);
            //     }
            // } catch (Exception e) {
            //     LOG.error("加载自定义配置文件失败", e);
            // }

            State loadedState = iStorage.load(configFile);
            if (loadedState != null) {
                myState.setSavedConfigs(loadedState.getSavedConfigs());
            }
        } else {
            LOG.info("自定义配置文件不存在，使用默认配置：" + customConfigPath);
        }
    }


    // 手动保存配置到自定义路径
    private void saveCustomState() {
        File configFile = customConfigPath.toFile();
        // try {
        //     // 使用XmlSerializer序列化配置文件
        //     // XmlSerializer.serializeInto(myState, configFile);
        //     XmlSerializer.serializeInto(myState, configFile);
        //     LOG.info("配置已保存到自定义路径：" + customConfigPath);
        // } catch (Exception e) {
        //     LOG.error("保存自定义配置文件失败", e);
        // }
        iStorage.save(myState, configFile);
    }

    // 静态方法获取实例（项目级别服务）
    public static InterceptorConfigurableStateCustomStorage getSafeInstance(Project project) {
        InterceptorConfigurableStateCustomStorage settings = project.getService(InterceptorConfigurableStateCustomStorage.class);
        return settings != null ? settings : new InterceptorConfigurableStateCustomStorage(project);
    }


    // 实现接口：获取当前状态（保存时调用）
    @Override
    public @NotNull State getState() {
        LOG.info("保存配置状态，共" + myState.getSavedConfigs().size() + "条规则");
        // 每次获取状态时，同步保存到自定义路径
        saveCustomState();
        // 返回新列表，避免外部修改原集合
        return myState;
    }

    public Project getProject() {
        return project;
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