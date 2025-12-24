package com.zach.plugin.action;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.intellij.notification.NotificationType;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.PlatformDataKeys;
import com.intellij.openapi.actionSystem.Presentation;
import com.intellij.openapi.application.ReadAction;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilBase;
import com.zach.config.InterceptorConfig;
import com.zach.config.MatchType;
import com.zach.config.ParamMatcher;
import com.zach.plugin.InterceptorConfigurableState;
import com.zach.utils.NotifiyUtils;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 在Method时，Contex Action
 *
 * @author zach_salt
 */
public class MethodContextAction extends AnAction {

    private static final Logger LOG = Logger.getInstance(MethodContextAction.class);

    // @Override
    // public @NotNull ActionUpdateThread getActionUpdateThread() {
    //     return ActionUpdateThread.BGT;
    // }

    // 动作执行逻辑
    @Override
    public void actionPerformed(@NotNull AnActionEvent e) {
        // 1. 获取上下文（项目、编辑器）
        Project project = e.getProject();
        Editor editor = e.getData(PlatformDataKeys.EDITOR);
        if (project == null || editor == null) {
            return;
        }

        // 2. 提交文档（避免Psi树与文档不同步）
        PsiDocumentManager.getInstance(project).commitAllDocuments();

        // 3. 获取光标处的PsiElement，并向上查找PsiMethod
        PsiElement element = PsiUtilBase.getElementAtCaret(editor);
        PsiMethod method = PsiTreeUtil.getParentOfType(element, PsiMethod.class);
        if (method == null) {
            return;
        }

        // 4. 执行具体业务逻辑（示例：弹出方法信息）
        String methodInfo = String.format(
                "方法名：%s\n所属类：%s\n返回类型：%s",
                method.getName(),
                method.getContainingClass().getName(),
                method.getReturnType().getPresentableText()
        );

        // String mainJVMClassName = PsiMethodUtil.getMainJVMClassName(method.getContainingClass());

        // 只有WARN、ERROR类型的日志才会在Console中展示, INFO日志会在idea.log中展示
        // LOG.warn("Class: " + mainJVMClassName);
        LOG.warn("Class: " + method.getContainingClass().getQualifiedName());
        LOG.warn("Method: " + method.getName());

        PsiParameterList parameterList = method.getParameterList();
        int parametersCount = parameterList.getParametersCount();
        List<ParamMatcher> paramMatchers = new ArrayList<>();
        for (int i = 0; i < parametersCount; i++) {

            PsiParameter parameter = parameterList.getParameter(i);
            if (parameter != null) {
                LOG.warn(StrUtil.format("Method Params Idx: {}, type: {}", i, parameter.getType().getCanonicalText()));
            }

            ParamMatcher paramMatcher = new ParamMatcher();
            paramMatcher.setParamIndex(i);
            if (parameter != null) {
                paramMatcher.setMatchValue(parameter.getType().getCanonicalText());
            }
            paramMatcher.setMatchType(MatchType.EQUALS);

            paramMatchers.add(paramMatcher);
        }

        String canonicalText = method.getReturnType().getCanonicalText();
        LOG.warn("Return Type: " + canonicalText);

        InterceptorConfigurableState safeInstance = InterceptorConfigurableState.getSafeInstance(project);

        List<InterceptorConfig> savedConfigs = safeInstance.getState().getSavedConfigs();


        InterceptorConfig config = new InterceptorConfig();
        config.setTargetClass(method.getContainingClass().getQualifiedName());
        config.setTargetMethod(method.getName());
        config.setParamMatchers(paramMatchers);
        config.setMockResult("555");
        config.setResultType(canonicalText);
        config.setEnabled(true);

        boolean anyMatch = savedConfigs.stream().anyMatch(item ->
                Objects.equals(item.getTargetClass(), config.getTargetClass()) &&
                        Objects.equals(item.getTargetMethod(), config.getTargetMethod()) &&
                        Objects.equals(item.getResultType(), config.getResultType())
        );

        if (!anyMatch) {
            savedConfigs.add(config);
            LOG.warn(StrUtil.format("config: [{}] added", JSONUtil.toJsonStr(config)));
        } else {
            LOG.warn(StrUtil.format("config: [{}] being", JSONUtil.toJsonStr(config)));
        }

        NotifiyUtils.showNotification(project, "方法信息", methodInfo, NotificationType.WARNING);

    }
    @Override
    public void update(@NotNull AnActionEvent e) {
        Presentation presentation = e.getPresentation();
        presentation.setVisible(false);
        presentation.setEnabled(false);

        Project project = e.getProject();
        Editor editor = e.getData(PlatformDataKeys.EDITOR);
        if (project == null || editor == null) {
            return;
        }

        // ✅ 使用 ReadAction.compute() 同步获取结果
        Boolean inMethod = ReadAction.compute(() -> {
            try {
                // 尽量避免 commitAllDocuments()（除非必要）
                PsiFile psiFile = PsiDocumentManager.getInstance(project).getPsiFile(editor.getDocument());
                if (psiFile == null) return false;

                int offset = editor.getCaretModel().getOffset();
                PsiElement element = psiFile.findElementAt(offset);
                if (element == null) return false;

                PsiMethod method = PsiTreeUtil.getParentOfType(element, PsiMethod.class);
                return method != null;
            } catch (Exception ex) {
                // 安全降级：任何异常都视为不在方法中
                return false;
            }
        });

        // ✅ 在 update() 主线程中设置 UI（安全！）
        if (Boolean.TRUE.equals(inMethod)) {
            presentation.setVisible(true);
            presentation.setEnabled(true);
        }
    }
}