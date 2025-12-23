package com.zach.ui;

import com.intellij.ide.plugins.IdeaPluginDescriptor;
import com.intellij.ide.plugins.PluginManagerCore;
import com.intellij.openapi.extensions.PluginDescriptor;
import com.intellij.openapi.extensions.PluginId;
import com.intellij.openapi.util.NlsContexts;
import com.intellij.ui.components.JBLabel;
import com.intellij.ui.components.JBTextField;
import com.intellij.ui.table.JBTable;
import com.intellij.util.ui.ColumnInfo;
import com.intellij.util.ui.FormBuilder;
import com.intellij.util.ui.ListTableModel;
// import com.zach.agent.InterceptorAgent;
import com.zach.agent.InterceptorAgent1;
import com.zach.config.InterceptorConfig;
import com.zach.config.ParamMatcher;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 插件配置面板（在 IDEA 设置中显示）
 */
public class InterceptorConfigPanel extends JPanel {

    // 配置列表
    private final List<InterceptorConfig> configs = new ArrayList<>();
    // 配置表格
    private final JBTable configTable;
    private final ListTableModel<InterceptorConfig> tableModel;

    public InterceptorConfigPanel() {
        super(new BorderLayout());

        getCurrentPluginDescriptor();

        // 初始化表格模型
        tableModel = new ListTableModel<>(new ColumnInfo[]{
                new CustomColumnInfo<String>("目标类") {
                    @Override
                    public String valueOf(InterceptorConfig config) {
                        return config.getTargetClass();
                    }
                },
                new CustomColumnInfo<String>("目标方法") {
                    @Override
                    public String valueOf(InterceptorConfig config) {
                        return config.getTargetMethod();
                    }
                },
                new CustomColumnInfo<String>("参数匹配") {
                    @Override
                    public String valueOf(InterceptorConfig config) {
                        List<ParamMatcher> matchers = config.getParamMatchers();
                        if (matchers == null || matchers.isEmpty()) {
                            return "无";
                        }
                        return matchers.stream()
                                .map(m -> String.format("第%d个参数%s%s",
                                        m.getParamIndex(), m.getMatchType(), m.getMatchValue()))
                                .reduce((a, b) -> a + "；" + b)
                                .orElse("无");
                    }
                },
                new CustomColumnInfo<String>("返回类型") {
                    @Override
                    public String valueOf(InterceptorConfig config) {
                        return config.getResultType();
                    }
                },
                new CustomColumnInfo<String>("Mock 结果") {
                    @Override
                    public String valueOf(InterceptorConfig config) {
                        return config.getMockResult();
                    }
                },
                new CustomColumnInfo<Boolean>("启用") {
                    @Override
                    public Boolean valueOf(InterceptorConfig config) {
                        return config.isEnabled();
                    }
                }
        }, configs);

        InterceptorAgent1.setGlobalConfigs(this.configs);

        configTable = new JBTable(tableModel);
        configTable.setPreferredScrollableViewportSize(new Dimension(800, 300));

        // 按钮面板
        JPanel buttonPanel = new JPanel();
        JButton addBtn = new JButton("添加规则");
        JButton editBtn = new JButton("编辑规则");
        JButton deleteBtn = new JButton("删除规则");

        addBtn.addActionListener(e -> showConfigDialog(null));
        editBtn.addActionListener(e -> {
            int selectedRow = configTable.getSelectedRow();
            if (selectedRow != -1) {
                InterceptorConfig config = tableModel.getItem(selectedRow);
                showConfigDialog(config);
            }
        });
        deleteBtn.addActionListener(e -> {
            int selectedRow = configTable.getSelectedRow();
            if (selectedRow != -1) {
                tableModel.removeRow(selectedRow);
            }
        });

        buttonPanel.add(addBtn);
        buttonPanel.add(editBtn);
        buttonPanel.add(deleteBtn);

        // 组装面板
        FormBuilder formBuilder = FormBuilder.createFormBuilder()
                .addComponent(new JBLabel("Java 方法拦截与 Mock 配置", JBLabel.CENTER))
                .addVerticalGap(10)
                .addComponent(new JScrollPane(configTable))
                .addVerticalGap(10)
                .addComponent(buttonPanel, 1);

        add(formBuilder.getPanel(), BorderLayout.CENTER);
    }

    // 自定义ColumnInfo子类
    private static class CustomColumnInfo<T> extends ColumnInfo<InterceptorConfig, T> {

        public CustomColumnInfo(@NlsContexts.ColumnName String name) {
            super(name);
        }

        @Override
        public @Nullable T valueOf(InterceptorConfig interceptorConfig) {
            return null;
        }
    }

    /**
     * 显示添加/编辑规则对话框
     */
    private void showConfigDialog(InterceptorConfig editConfig) {
        boolean isEdit = editConfig != null;
        InterceptorConfig config = isEdit ? editConfig : new InterceptorConfig();

        // 对话框组件
        JDialog dialog = new JDialog();
        dialog.setTitle(isEdit ? "编辑规则" : "添加规则");
        dialog.setModal(true);
        dialog.setSize(600, 400);
        dialog.setLocationRelativeTo(null);

        // 表单组件
        JBTextField classField = new JBTextField(config.getTargetClass(), 30);
        JBTextField methodField = new JBTextField(config.getTargetMethod(), 30);
        JBTextField resultTypeField = new JBTextField(config.getResultType(), 30);
        JBTextField mockResultField = new JBTextField(config.getMockResult(), 30);
        JCheckBox enabledBox = new JCheckBox("启用", config.isEnabled());

        // 组装表单
        JPanel formPanel = FormBuilder.createFormBuilder()
                .addLabeledComponent("目标类（全限定名，支持*）：", classField)
                .addLabeledComponent("目标方法（支持*）：", methodField)
                .addLabeledComponent("返回类型（全限定名）：", resultTypeField)
                .addLabeledComponent("Mock 结果（支持JSON）：", mockResultField)
                .addComponent(enabledBox)
                .getPanel();

        // 按钮面板
        JPanel btnPanel = new JPanel();
        JButton saveBtn = new JButton("保存");
        JButton cancelBtn = new JButton("取消");

        saveBtn.addActionListener(e -> {
            // 保存配置
            config.setTargetClass(classField.getText().trim());
            config.setTargetMethod(methodField.getText().trim());
            config.setResultType(resultTypeField.getText().trim());
            config.setMockResult(mockResultField.getText().trim());
            config.setEnabled(enabledBox.isSelected());

            if (!isEdit) {
                tableModel.addRow(config);
            } else {
                tableModel.fireTableDataChanged();
            }

            // 将配置传递给 Agent
            // InterceptorAgent.setGlobalConfigs(configs);


            dialog.dispose();
        });

        cancelBtn.addActionListener(e -> dialog.dispose());

        btnPanel.add(saveBtn);
        btnPanel.add(cancelBtn);

        // 组装对话框
        dialog.add(formPanel, BorderLayout.CENTER);
        dialog.add(btnPanel, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    // 获取当前配置（供插件保存）
    public List<InterceptorConfig> getConfigs() {
        return new ArrayList<>(configs);
    }

    // 设置配置（供插件加载）
    public void setConfigs(List<InterceptorConfig> configs) {
        this.configs.clear();
        this.configs.addAll(configs);
        tableModel.fireTableDataChanged();
        // InterceptorAgent.setGlobalConfigs(this.configs);
    }


    // 获取当前插件的PluginDescriptor
    private static PluginDescriptor getCurrentPluginDescriptor() {
        // 方式1：通过当前类的类加载器定位插件（推荐）
        System.out.println(PluginManagerCore.CORE_ID);
        // IdeaPluginDescriptor plugin = PluginManagerCore.getPlugin(PluginManagerCore.CORE_ID);

        PluginId pluginId = PluginId.getId("com.zach.method-interceptor-plugin");
        System.out.println(pluginId);

        IdeaPluginDescriptor plugin = PluginManagerCore.getPlugin(pluginId);
        // 方式2：如果知道插件ID，也可以直接通过ID获取
        // return PluginManagerCore.getPlugin(PluginId.getId("your.plugin.id"));

        Path pluginPath = plugin.getPluginPath();
        System.out.println(pluginPath.toAbsolutePath());
        return plugin;
    }
}