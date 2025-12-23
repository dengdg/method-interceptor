package com.zach.ui;

import com.intellij.openapi.fileChooser.FileChooser;
import com.intellij.openapi.fileChooser.FileChooserDescriptor;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiClass;
import com.intellij.psi.PsiFile;
import com.intellij.psi.PsiManager;
import com.intellij.psi.search.FilenameIndex;
import com.intellij.psi.search.GlobalSearchScope;

import java.util.ArrayList;
import java.util.List;

public class ClassSelector {
    /**
     * 选择多个Java类
     *
     * @param project 当前项目
     * @return 选中的PsiClass列表
     */
    public List<PsiClass> chooseMultipleClasses(Project project) {
        // 定义文件选择器的过滤规则：只显示Java文件
        FileChooserDescriptor descriptor = new FileChooserDescriptor(true,
                false, false, false, false, true) {
            @Override
            public boolean isFileVisible(VirtualFile file, boolean showHiddenFiles) {
                return file.getName().endsWith(".java") && super.isFileVisible(file, showHiddenFiles);
            }
        };
        descriptor.setTitle("选择多个Java类");

        // 弹出文件选择对话框，支持多选
        VirtualFile[] selectedFiles = FileChooser.chooseFiles(descriptor, project, null);
        List<PsiClass> selectedClasses = new ArrayList<>();

        if (selectedFiles != null) {
            PsiManager psiManager = PsiManager.getInstance(project);
            for (VirtualFile file : selectedFiles) {
                PsiFile psiFile = psiManager.findFile(file);
                if (psiFile instanceof com.intellij.psi.PsiJavaFile) {
                    // 获取Java文件中的所有类（包括内部类）
                    PsiClass[] classes = ((com.intellij.psi.PsiJavaFile) psiFile).getClasses();
                    for (PsiClass psiClass : classes) {
                        selectedClasses.add(psiClass);
                    }
                }
            }
        }
        return selectedClasses;
    }
}