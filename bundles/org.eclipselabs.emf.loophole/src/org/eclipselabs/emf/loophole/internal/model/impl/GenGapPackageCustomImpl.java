/*******************************************************************************
 * Copyright (c) 2013 Obeo.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 * 
 * Contributors:
 *     Obeo - initial API and implementation
 *******************************************************************************/
package org.eclipselabs.emf.loophole.internal.model.impl;

import java.text.MessageFormat;
import java.util.Iterator;

import org.eclipse.emf.codegen.ecore.genmodel.GenClass;
import org.eclipse.emf.codegen.ecore.genmodel.GenPackage;
import org.eclipse.emf.ecore.EPackage;
import org.eclipselabs.emf.loophole.internal.generator.GenGapModelUtil;
import org.eclipselabs.emf.loophole.internal.model.GenGapPackage;
import org.eclipselabs.emf.loophole.internal.model.metadata.LoopholeFactory;

/**
 * @author <a href="mailto:mikael.barbero@obeo.fr">Mikael Barbero</a>
 * 
 */
public class GenGapPackageCustomImpl extends BasicGenGapPackageImpl {

	/**
	 * {@inheritDoc}
	 * 
	 * @see org.eclipselabs.emf.loophole.internal.model.impl.BasicGenGapPackageImpl#reconcile()
	 */
	@Override
	public boolean reconcile() {
		GenPackage genPackage = getGenPackage();
		if (genPackage == null || genPackage.eIsProxy() || genPackage.eResource() == null) {
			return false;
		} else {
			for (Iterator<GenGapPackage> i = getNestedGenGapPackages().iterator(); i.hasNext();) {
				GenGapPackage nestedGenGapPackage = i.next();
				if (!nestedGenGapPackage.reconcile()) {
					i.remove();
				}
			}

			initialize(genPackage);
			return true;
		}
	}

	/**
	 * {@inheritDoc}
	 * 
	 * @see org.eclipselabs.emf.loophole.internal.model.impl.BasicGenGapPackageImpl#reconcile(org.eclipselabs.emf.loophole.internal.model.GenGapPackage)
	 */
	@Override
	public boolean reconcile(GenGapPackage oldGenGapPackage) {
		if (!isEPackageMatching(oldGenGapPackage)) {
			return false;
		}

		for (GenGapPackage nestedGenGapPackage : getNestedGenGapPackages()) {
			for (GenGapPackage oldNestedGenGapPackage : oldGenGapPackage.getNestedGenGapPackages()) {
				if (nestedGenGapPackage.reconcile(oldNestedGenGapPackage)) {
					break;
				}
			}
		}
		reconcileSettings(oldGenGapPackage);
		return true;
	}

	private boolean isEPackageMatching(GenGapPackage other) {
		if (genPackage == null) {
			return false;
		}
		EPackage otherPackage = other.getGenPackage().getEcorePackage();
		EPackage targetPackage = genPackage.getEcorePackage();
		return targetPackage.getNsURI() == null ? targetPackage.getName().equals(otherPackage.getName())
				: targetPackage.getNsURI().equals(otherPackage.getNsURI());
	}

	/**
	 * @param oldGenGapPackage
	 */
	public void reconcileSettings(GenGapPackage oldGenGapPackage) {
		setCustomClassPackageSuffix(oldGenGapPackage.getCustomClassPackageSuffix());
		setCustomProviderPackageSuffix(oldGenGapPackage.getCustomProviderPackageSuffix());
	}

	/**
	 * @param ePackage
	 */
	public void initialize(GenPackage genPackage) {
		if (genPackage != getGenPackage()) {
			setGenPackage(genPackage);

			setCustomClassPackageSuffix(genPackage.getClassPackageSuffix());
			setCustomProviderPackageSuffix(genPackage.getProviderPackageSuffix());
		}

		for (GenPackage nestedGenPackage : genPackage.getNestedGenPackages()) {
			GenGapPackage nestedGenGapPackage = LoopholeFactory.eINSTANCE.createGenGapPackage();
			getNestedGenGapPackages().add(nestedGenGapPackage);
			((GenGapPackageCustomImpl) nestedGenGapPackage).initialize(nestedGenPackage);
		}
	}

	public GenGapPackage findGenGapPackage(GenPackage genPackage) {
		for (GenGapPackage genGapPackage : getNestedGenGapPackages()) {
			if (genGapPackage.getGenPackage() == genPackage) {
				return genGapPackage;
			}
		}
		return null;
	}

	@Override
	public String getCustomQualifiedClassName(GenClass genClass) {
		String packagePath;
		if (getCustomClassPackageSuffix() != null) {
			packagePath = genClass.getGenPackage().getQualifiedPackageName() + "." + getCustomClassPackageSuffix();
		} else {
			packagePath = genClass.getGenPackage().getClassPackageName();
		}
		return packagePath + "." + applyNamePattern(genClass.getClassName());
	}

	@Override
	public String getCustomQualifiedProviderClassName(GenClass genClass) {
		String packagePath;
		if (getCustomProviderPackageSuffix() != null) {
			packagePath = genClass.getGenPackage().getQualifiedPackageName() + "." + getCustomProviderPackageSuffix();
		} else {
			packagePath = genPackage.getProviderPackageName();
		}
		return packagePath + "." + applyNamePattern(genClass.getProviderClassName());
	}

	protected String applyNamePattern(String className) {
		return MessageFormat.format(GenGapModelUtil.getRootGenGapModel(this).getCustomClassNamePattern(), className);
	}

}
