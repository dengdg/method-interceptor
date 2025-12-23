package com.zach.plugin.action;

import cn.hutool.core.util.StrUtil;
import com.intellij.openapi.actionSystem.*;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.psi.*;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.psi.util.PsiUtilBase;
import org.jetbrains.annotations.NotNull;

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
        if (project == null || editor == null) return;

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
        for (int i = 0; i < parametersCount; i++) {
            PsiParameter parameter = parameterList.getParameter(i);
            if (parameter != null) {
                LOG.warn(StrUtil.format("Method Params Idx: {}, type: {}", i, parameter.getType().getCanonicalText()));
            }
        }

        String canonicalText = method.getReturnType().getCanonicalText();
        LOG.warn("Return Type: " + canonicalText);

        Messages.showInfoMessage(project, methodInfo, "方法信息");
    }

    // 动态更新Action的显示状态（是否可见、可用）
    @Override
    public void update(@NotNull AnActionEvent e) {
        Presentation presentation = e.getPresentation();
        // 默认隐藏
        presentation.setVisible(false);
        presentation.setEnabled(false);

        // 1. 获取上下文
        Project project = e.getProject();
        Editor editor = e.getData(PlatformDataKeys.EDITOR);
        if (project == null || editor == null) {
            return;
        }

        // 2. 提交文档并获取PsiMethod
        PsiDocumentManager.getInstance(project).commitAllDocuments();
        PsiElement element = PsiUtilBase.getElementAtCaret(editor);
        PsiMethod method = PsiTreeUtil.getParentOfType(element, PsiMethod.class);

        // 3. 如果是方法，显示并启用Action
        if (method != null) {
            presentation.setVisible(true);
            presentation.setEnabled(true);
        }
    }
}