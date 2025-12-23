package com.zach.agent;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellij.ide.plugins.IdeaPluginDescriptor;
import com.intellij.ide.plugins.PluginManagerCore;
import com.intellij.notification.*;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.extensions.PluginDescriptor;
import com.intellij.openapi.extensions.PluginId;
import com.intellij.openapi.project.Project;
import com.zach.config.InterceptorConfig;
import com.zach.plugin.InterceptorConfigurableState;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * @author zach_salt
 */
public class AgentJarManager {

    private static final Logger LOG = Logger.getInstance(AgentJarManager.class);

    private static PluginDescriptor getCurrentPluginDescriptor() {

        // 方式1：通过当前类的类加载器定位插件（推荐）
        // System.out.println(PluginManagerCore.CORE_ID);
        // IdeaPluginDescriptor plugin = PluginManagerCore.getPlugin(PluginManagerCore.CORE_ID);

        PluginId pluginId = PluginId.getId("com.zach.method-interceptor-plugin");
        System.out.println(pluginId);

        LOG.info(StrUtil.format("Plugin ID: {}", pluginId));

        IdeaPluginDescriptor plugin = PluginManagerCore.getPlugin(pluginId);
        // 方式2：如果知道插件ID，也可以直接通过ID获取
        // return PluginManagerCore.getPlugin(PluginId.getId("your.plugin.id"));

        if (plugin == null) {
            return null;
        }

        Path pluginPath = plugin.getPluginPath();
        System.out.println(pluginPath.toAbsolutePath());
        LOG.info(StrUtil.format("Plugin AbsolutePath: {}", pluginPath.toAbsolutePath()));
        return plugin;
    }


    /**
     * 获取Agent的位置
     *
     * @return agent的位置
     */
    public static String ensureAgentJar() {
        try {
            PluginDescriptor currentPluginDescriptor = getCurrentPluginDescriptor();

            if (currentPluginDescriptor == null) {
                LOG.info("PluginDescriptor Not Found");
                return null;
            }

            File dir = new File(currentPluginDescriptor.getPluginPath().toUri());
            if (!dir.exists()) {
                LOG.info("Agent Jar Not Found");
                return null;
            }

            File jar = new File(dir, "agent/method-interceptor-agent.jar");
            return jar.getAbsolutePath();
        } catch (Exception e) {
            LOG.error("ensureAgentJar Error", e);
            throw new RuntimeException(e);
        }
    }


    /**
     * 写成临时文件
     * @param configs
     * @return
     * @throws Exception
     */
    public static String writeConfigsToTemp(List<InterceptorConfig> configs) throws Exception {
        File dir = new File(com.intellij.openapi.util.io.FileUtil.getTempDirectory(), "method-interceptor-agent");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        File json = new File(dir, "interceptor-configs.json");
        ObjectMapper mapper = new ObjectMapper();
        byte[] bytes = mapper.writeValueAsBytes(configs);
        Files.write(json.toPath(), bytes);
        return json.getAbsolutePath();
    }
}
