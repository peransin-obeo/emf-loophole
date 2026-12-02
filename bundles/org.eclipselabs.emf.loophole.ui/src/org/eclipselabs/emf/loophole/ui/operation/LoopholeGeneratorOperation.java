/**
 * Copyright (c) 2013 Obeo.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 * 
 * Contributors:
 *      Obeo - initial API and implementation
 */
package org.eclipselabs.emf.loophole.ui.operation;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.Path;
import org.eclipse.core.runtime.SubMonitor;
import org.eclipse.emf.codegen.ecore.genmodel.GenModel;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenBaseGeneratorAdapter;
import org.eclipse.emf.codegen.ecore.genmodel.presentation.GeneratorUIUtil.GeneratorOperation;
import org.eclipse.swt.widgets.Shell;
import org.eclipselabs.emf.loophole.internal.model.GenGapModel;

public class LoopholeGeneratorOperation extends GeneratorOperation {

	private GenGapModel genGapModel;
    
	public LoopholeGeneratorOperation(Shell shell, List<Object[]> generatorAndArgumentsList) {
		super(shell, generatorAndArgumentsList);
	}

	public LoopholeGeneratorOperation(Shell shell) {
		super(shell);
	}
	
	protected IFolder prepareFolder(Object[] genArgs, SubMonitor subMonitor) throws CoreException {
        GenModel genModel = genGapModel.getGenModel();
        
        String directory = null;
        boolean clean = false;
        
        Object projectType = genArgs[2];        
        if (GenBaseGeneratorAdapter.MODEL_PROJECT_TYPE.equals(projectType)) {
            clean = genGapModel.isCleanModelDirectory();
            directory = genModel.getModelDirectory();
        } else if (GenBaseGeneratorAdapter.EDIT_PROJECT_TYPE.equals(projectType)) {
            clean = genGapModel.isCleanEditDirectory();
            directory = genModel.getEditDirectory();
        }
        if (directory == null) {
            return null;
        }
        IFolder folder = ResourcesPlugin.getWorkspace().getRoot().getFolder(new Path(directory));
        if (clean) {            
            folder.delete(true, subMonitor.newChild(10));
        }
        return folder;
	}
	
	@Override
	protected void execute(IProgressMonitor progressMonitor) throws CoreException, InvocationTargetException, InterruptedException {
		SubMonitor subMonitor = SubMonitor.convert(progressMonitor, 100);
		if (genGapModel != null) {
			for (Object[] task : generatorAndArgumentsList) {
			    prepareFolder(task, subMonitor);
			}
		}
		subMonitor.setWorkRemaining(80);
		super.execute(subMonitor.newChild(80));
	}
	
	public void setGenGapModel(GenGapModel genGapModel) {
		this.genGapModel = genGapModel;
	}

}
