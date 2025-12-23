package com.zach.store.impl;


import cn.hutool.json.JSON;
import cn.hutool.json.JSONUtil;
import com.github.weisj.jsvg.T;
import com.intellij.openapi.diagnostic.Logger;
import com.zach.plugin.InterceptorConfigurableState;
import com.zach.store.IStorage;
import lombok.Getter;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;
import org.yaml.snakeyaml.representer.Representer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.util.Map;

@Getter
public class YmlStorage<T> implements IStorage<T> {

    private static final Logger LOG = Logger.getInstance(YmlStorage.class);

    // SnakeYAML 实例（配置为美观的输出格式）
    private final Yaml yaml;

    private final Class<T> clazz;

    public YmlStorage(Class<T> clazz) {

        // 2. 配置 SnakeYAML（支持自定义对象的序列化/反序列化，美化输出）
        DumperOptions dumperOptions = new DumperOptions();
        dumperOptions.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK); // 块式输出（更易读）
        dumperOptions.setIndent(2); // 缩进2个空格
        dumperOptions.setPrettyFlow(true);

        // 禁用 SnakeYAML 的默认注解（避免序列化时出现多余的类信息）
        Representer representer = new Representer(dumperOptions);
        representer.getPropertyUtils().setSkipMissingProperties(true);

        // 初始化 Yaml 实例
        this.yaml = new Yaml(representer, dumperOptions);

        this.clazz = clazz;
    }

    @Override
    public void save(T t, File configFile) {
        try (FileWriter writer = new FileWriter(configFile)) {
            // 序列化 State 对象到 YAML
            yaml.dump(t, writer);
            LOG.info("配置已保存到 YAML 文件：" + configFile.getAbsolutePath());
        } catch (Exception e) {
            LOG.error("保存 YAML 配置文件失败", e);
        }
    }

    @Override
    public T load(File file) {
        try {
            Map map = yaml.loadAs(new FileInputStream(file), Map.class);
            return JSONUtil.toBean(JSONUtil.toJsonStr(map), clazz);
        } catch (FileNotFoundException e) {
            LOG.error("加载 YAML 配置文件失败", e);
        }
        return null;
    }

}
