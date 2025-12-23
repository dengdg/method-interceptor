package com.zach.plugin.action;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.intellij.configurationStore.ComponentSerializationUtil;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.JDOMUtil;
import com.intellij.openapi.vfs.VirtualFile;
import com.sun.tools.attach.AgentInitializationException;
import com.sun.tools.attach.AgentLoadException;
import com.sun.tools.attach.AttachNotSupportedException;
import com.sun.tools.attach.VirtualMachine;
import com.zach.agent.AgentJarManager;
import com.zach.config.InterceptorConfig;
import com.zach.plugin.InterceptorConfigurableState;
import com.zach.plugin.service.MyRuntimeGlobalService;
import org.jdom.Element;
import org.jdom.JDOMException;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * 处理推送文件内容到给Agent中，实现动态调整，拦截的类、方法和返回的接口等信息
 *
 * @author zach_salt
 */
public class PushFileChangedAction extends AnAction {

    private static final Logger LOG = Logger.getInstance(PushFileChangedAction.class);

    /**
     * 支持文件内容推送的文件名
     */
    public static final String TARGET_FILE_NAME_NAME = "method-interceptor-plugin.xml";

    @Override
    public @NotNull ActionUpdateThread getActionUpdateThread() {
        return ActionUpdateThread.BGT;
    }

    @Override
    public void update(@NotNull AnActionEvent e) {

        // super.update(e);
        // 1. 获取选中的虚拟文件
        VirtualFile selectVirtualFile = CommonDataKeys.VIRTUAL_FILE.getData(e.getDataContext());

        boolean isVisiable = selectVirtualFile != null && !selectVirtualFile.isDirectory() &&
                TARGET_FILE_NAME_NAME.equals(selectVirtualFile.getName());

        // 只有符合条件才显示和可用
        e.getPresentation().setVisible(isVisiable);
        e.getPresentation().setEnabled(isVisiable);
    }

    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {

        // 1. 获取选中的文件
        VirtualFile selectVirtualFile = CommonDataKeys.VIRTUAL_FILE.getData(e.getDataContext());
        if (selectVirtualFile == null) {
            return;
        }

        // 2. 自定义业务逻辑（示例：显示提示、修改文件、生成扩展内容等）
        // Messages.showInfoMessage("对特定文件执行扩展操作：" + selectVirtualFile.getPath(), "操作成功");

        // 3. 此处可添加具体扩展逻辑，如：
        // - 修改文件内容
        // - 生成相关辅助文件
        // - 调用外部工具处理文件等

        Project project = e.getProject();

        // 场景1：编辑器右键（EditorPopupMenu）→ 获取当前编辑器的文件
        Editor editor = e.getData(PlatformDataKeys.EDITOR);
        FileDocumentManager documentManager = FileDocumentManager.getInstance();
        if (editor != null) {
            Document document = editor.getDocument();
            saveAndReloadFormDisk(documentManager, document, project);
        } else {
            saveAndReloadFormDisk(documentManager, documentManager.getDocument(selectVirtualFile), project);
        }


        // 手动加载配置文件, 有问题，无法正常解析内容
        try {
            // 手动读取配置文件并触发loadState
            // PersistentStateComponent

            // region Description
            // ddd
            // endregion

            // 配置文件dom信息
            //<editor-fold desc="配置文件dom配置信息" defaultstate="collapsed">
            //
            // <?xml version="1.0" encoding="UTF-8"?>
            //         <project version="4">
            //         <component name="InterceptorConfigurableState">
            //         <savedConfigs>
            //         <InterceptorConfig>
            //         <option name="mockResult" value="1" />
            //         <option name="resultType" value="1" />
            //         <option name="targetClass" value="1" />
            //         <option name="targetMethod" value="11112245678996793-8" />
            //         </InterceptorConfig>
            //         </savedConfigs>
            //         </component>
            //         </project>
            //
            //</editor-fold>

            //<editor-fold desc="dsfdsfdsf" defaultstate="collapsed">
            Element element = JDOMUtil.load(selectVirtualFile.getInputStream());
            Element parentElement = element.getChildren().getFirst();
            // Element parentElement = (Element) element.getContent().getFirst();
            ComponentSerializationUtil.loadComponentState(InterceptorConfigurableState.getSafeInstance(project),
                    parentElement);
            //</editor-fold>
            //
            // InterceptorConfigurableState interceptorConfigurableState =
            //         XmlSerializer.deserialize(JDOMUtil.load(selectVirtualFile.getInputStream())),
            //         InterceptorConfigurableState.class);
            // InterceptorConfigurableState.State state = interceptorConfigurableState.getState();
            // InterceptorConfigurableState safeInstance = InterceptorConfigurableState.getSafeInstance(project);
            // // safeInstance.loadState(state);
        } catch (JDOMException | IOException ex) {
            throw new RuntimeException(ex);
        }

        // 主动触发一次状态重新加载，将本地磁盘配置的文件中的内容刷新到State中
        InterceptorConfigurableState safeInstance = InterceptorConfigurableState.getSafeInstance(project);

        String agentJar = AgentJarManager.ensureAgentJar();
        List<InterceptorConfig> configs = InterceptorConfigurableState.getSafeInstance(project).getConfigs();
        try {

            String jsonPath = AgentJarManager.writeConfigsToTemp(configs);

            if (Objects.isNull(agentJar) ||
                    StrUtil.isEmpty(agentJar) ||
                    StrUtil.isEmpty(jsonPath) ||
                    !new File(agentJar).exists()) {
                return;
            }

            for (Long targetPid : MyRuntimeGlobalService.getInstance().getPid()) {

                VirtualMachine vm = VirtualMachine.attach(targetPid + "");

                // 步骤2：卸载旧Agent（核心：移除ClassFileTransformer、关闭Agent资源）
                // 注意：JVM没有直接的“卸载Agent”API，需通过Agent自身提供卸载逻辑
                // 方式：通过vm.loadAgent执行Agent的卸载命令（需Agent实现自定义卸载入口）
                // 传递"unload"参数给Agent的agentmain
                // vm.loadAgent(agentJar, "unload");
                // 步骤3：重新加载新Agent
                // 动态加载新Agent
                // vm.loadAgent(agentJar, "=" + jsonPath + " -agentlib:jdwp=transport=dt_socket,server=y,suspend=y," +
                //         "address=*:8000");

                try {
                    // 构造规范的参数：action=reload 直接触发重新加载（无需先unload再load）
                    // String agentArgs = String.format("action=reload&jsonPath=%s", jsonPath);
                    String agentArgs = jsonPath;

                    // 2. 调用loadAgent传递参数（利用Agent单例处理reload，避免多次加载）
                    try {
                        vm.loadAgent(agentJar, "unload");
                        vm.loadAgent(agentJar, agentArgs);
                    } catch (AgentLoadException e1) {
                        // 若Agent已加载，捕获异常并尝试通过系统属性传递参数（备选方案）
                        // vm.setSystemProperty("agent.action", "reload");
                        // vm.setSystemProperty("agent.jsonPath", jsonPath);
                        // 触发Agent的重新加载逻辑（需Agent监听系统属性变化）
                        LOG.info(e1);
                    }

                } finally {
                    vm.detach();
                }
            }

        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }

        Messages.showInfoMessage(StrUtil.format("state: {}", JSONUtil.toJsonStr(safeInstance.getState().getSavedConfigs())), "操作成功");
        System.out.println(StrUtil.format("state: {}", JSONUtil.toJsonStr(safeInstance.getState().getSavedConfigs())));
        System.out.println(StrUtil.format("对特定文件执行扩展操作：{}", selectVirtualFile.getPath()));
    }

    /**
     * 如何文件没有保存，就保存文件，并reload文档内容
     *
     * @param documentManager 文档管理器
     * @param document        文档
     * @param project         项目
     */
    private void saveAndReloadFormDisk(FileDocumentManager documentManager, Document document, Project project) {
        if (documentManager.isDocumentUnsaved(document)) {
            // 如果文档有未保存的更改，则为 true;否则为 false。
            documentManager.saveDocument(document);
        }
    }
}

