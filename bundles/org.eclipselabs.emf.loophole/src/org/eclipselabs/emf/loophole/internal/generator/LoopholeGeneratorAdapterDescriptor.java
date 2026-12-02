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
package org.eclipselabs.emf.loophole.internal.generator;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.codegen.ecore.generator.GeneratorAdapterFactory;
import org.eclipse.emf.codegen.ecore.genmodel.GenBase;
import org.eclipse.emf.codegen.ecore.genmodel.GenClass;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenClassGeneratorAdapter;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenEnumGeneratorAdapter;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenModelGeneratorAdapter;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenModelGeneratorAdapterFactory;
import org.eclipse.emf.codegen.ecore.genmodel.generator.GenPackageGeneratorAdapter;
import org.eclipse.emf.codegen.util.ImportManager;
import org.eclipse.emf.common.notify.Adapter;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.common.util.WrappedException;
import org.eclipse.emf.ecore.resource.URIConverter;
import org.eclipselabs.emf.loophole.internal.model.GenGapModel;
import org.eclipselabs.emf.loophole.internal.model.GenGapPackage;

/**
 * @author Mikaël Barbero - Remove any MWE dependencies
 */
public class LoopholeGeneratorAdapterDescriptor implements GeneratorAdapterFactory.Descriptor {

    interface CustomClassCall { // Should be BiFunction
        // Identification
        String getTargetName(GenClass genClass);

        String apply(GenGapPackage pkg, GenClass clss);

        // Generation
        String getCustomDirectory(LoopholeGeneratorAdapterDescriptor ad);

        boolean isGenerateStub(LoopholeGeneratorAdapterDescriptor ad);

        void generateStub(LoopholeGeneratorAdapterDescriptor ad, String targetClassName, String customName, URI path);
        
    }

    private final static CustomClassCall MODEL_CALL = new CustomClassCall() {
        public String getTargetName(GenClass genClass) {
            return genClass.getQualifiedClassName();
        }

        public String apply(GenGapPackage genGapPackage, GenClass genClass) {
            return genGapPackage.getCustomQualifiedClassName(genClass);
        }
        
        public String getCustomDirectory(LoopholeGeneratorAdapterDescriptor ad) {
            return ad.genGapModel.getCustomModelDirectory();
        }

        public boolean isGenerateStub(LoopholeGeneratorAdapterDescriptor ad) {
            return ad.genGapModel.isGenerateCustomClasses();
        }

        public void generateStub(LoopholeGeneratorAdapterDescriptor ad, String targetClassName, String customName, URI path) {
            ad.generateCustomClass(targetClassName, customName, path);
        }
        
        @Override
        public String toString() {
            return "ModelGenerationCall";
        }
    };

    private final static CustomClassCall EDIT_CALL = new CustomClassCall() {
        public String getTargetName(GenClass genClass) {
            return genClass.getQualifiedProviderClassName();
        }

        public String apply(GenGapPackage genGapPackage, GenClass genClass) {
            return genGapPackage.getCustomQualifiedProviderClassName(genClass);
        }

        public String getCustomDirectory(LoopholeGeneratorAdapterDescriptor ad) {
            return ad.genGapModel.getCustomEditDirectory();
        }

        public boolean isGenerateStub(LoopholeGeneratorAdapterDescriptor ad) {
            return ad.genGapModel.isGenerateCustomProviders();
        }

        public void generateStub(LoopholeGeneratorAdapterDescriptor ad, String targetClassName, String customName, URI path) {
            ad.generateCustomProvider(targetClassName, customName, path);
        }
        
        @Override
        public String toString() {
            return "EditGenerationCall";
        }
    };

    private final GenGapModel genGapModel;

    public LoopholeGeneratorAdapterDescriptor(GenGapModel genGapModel) {
        this.genGapModel = genGapModel;
    }

    protected static Map<String, String> createMapper(GenGapModel genGapModel, CustomClassCall classProvider) {
        Map<String, String> qNameToCustomQName = new HashMap<String, String>();

        for(GenGapPackage genGapPackage: genGapModel.getGenGapPackages()) {
            fillCustomNames(qNameToCustomQName, genGapPackage, classProvider);
        }
        return Collections.unmodifiableMap(qNameToCustomQName);
    }

    protected static Map<String, String> fillCustomNames(Map<String, String> register, GenGapPackage genGapPackage, CustomClassCall call) {
        for (GenClass genClass : genGapPackage.getGenPackage().getGenClasses()) {
            register.put(call.getTargetName(genClass), call.apply(genGapPackage, genClass));
        }
        for(GenGapPackage nestedPackage: genGapPackage.getNestedGenGapPackages()) {
            fillCustomNames(register, nestedPackage, call);
        }
        return register;
    }

    public GeneratorAdapterFactory createAdapterFactory() {
        return new LoopholeGenModelGeneratorAdapterFactory();
    }

    protected void appendCopyright(StringBuilder sb) {
        if (genGapModel.getGenModel().getCopyrightText() != null) {
            sb.append("/*\n");
            // getCopyright(...) does not indent 1st line.
            sb.append(" *").append(genGapModel.getGenModel().getCopyright(" *")).append("\n");
            sb.append(" */\n");
        }
    }

    protected void appendImportStatement(StringBuilder sb, String className) {
        sb.append("import ").append(className).append(";\n");
    }
    
    protected String appendImportClass(StringBuilder sb, String customPackageName, String className) {
        int lastIndexOfDot = className.lastIndexOf('.');
        String packageName = className.substring(0, lastIndexOfDot);
        if (!customPackageName.equals(packageName)) {
            appendImportStatement(sb, className);
        }
        return className.substring(lastIndexOfDot+1);
    }
    
    protected String initClass(StringBuilder sb, String className, String customClassName, List<String> imports) {
        appendCopyright(sb);
        int customLastIndexOfDot = customClassName.lastIndexOf('.');
        String customPackageName = customClassName.substring(0, customLastIndexOfDot);
        String simpleClassName = customClassName.substring(customLastIndexOfDot+1);
        sb.append("package ").append(customPackageName).append(";\n\n");
        for (String importClass : imports) {
            appendImportStatement(sb, importClass);
        }
        
        String extendedSimpleName = appendImportClass(sb, customPackageName, className);
        sb.append("\n");
        
        sb.append("public class ").append(simpleClassName).append(" extends ").append(extendedSimpleName).append(" {\n\n");
        return simpleClassName;
    }
    
    protected void generateCustomClass(String className, String customClassName, URI path) {
        StringBuilder sb = new StringBuilder();
        initClass(sb, className, customClassName, Collections.<String>emptyList());
        sb.append("}\n");
        saveFile(path, sb);
    }

    private static final List<String> PROVIDER_IMPORTS = Arrays.asList("org.eclipse.emf.common.notify.AdapterFactory");
    
    protected void generateCustomProvider(String className, String customClassName, URI path) {
        StringBuilder sb = new StringBuilder();
        String simpleClassName = initClass(sb, className, customClassName, PROVIDER_IMPORTS);
        sb.append("\tpublic ").append(simpleClassName).append("(AdapterFactory adapterFactory) {\n");
        sb.append("\t\tsuper(adapterFactory);\n");
        sb.append("\t}\n");
        sb.append("}\n");

        saveFile(path, sb);
    }
    
    private static final void saveFile(URI path, StringBuilder content) {
        try {
            OutputStream stream = URIConverter.INSTANCE.createOutputStream(path);
            stream.write(content.toString().getBytes());
            stream.close();
        } catch (IOException e) {
            throw new WrappedException(e);
        }
    }

    /**
     * @author Sebastian Zarnekow - Initial contribution and API
     * @author Mikaël Barbero - Remove any MWE dependencies
     */
    protected class LoopholeGenModelGeneratorAdapterFactory extends GenModelGeneratorAdapterFactory {

        private static final String DEFAULT_IPAF_CLASS = "org.eclipse.emf.codegen.ecore.templates.edit.ItemProviderAdapterFactory";
        private static final String PATCH_IPAF_CLASS = "org.eclipselabs.emf.loophole.internal.generator.edit.ItemProviderAdapterFactory";
        
        private Map<String, String> editQNameToCustomQName;
        private Map<String, String> modelQNameToCustomQName;

        protected LoopholeGenModelGeneratorAdapterFactory() {
            modelQNameToCustomQName = createMapper(genGapModel, MODEL_CALL);
            editQNameToCustomQName = createMapper(genGapModel, EDIT_CALL);
        }

        protected ImportManager createLoopholeImportManager(String packageName, String className, Object generatingObject) {
            ImportManager importManager = new LoopholeImportManager(packageName, this);
            importManager.addMasterImport(packageName, className);
            if (generatingObject != null) {
                ((GenBase) generatingObject).getGenModel().setImportManager(importManager);
            }
            return importManager;
        }
        
        @Override
        public Adapter createGenClassAdapter() {
            if (genClassGeneratorAdapter == null) {
                genClassGeneratorAdapter = new GenClassGeneratorAdapter(this) {
                    @Override
                    protected void createImportManager(String packageName, String className) {
                        importManager = createLoopholeImportManager(packageName, className, generatingObject);
                    }
                };
            }
            return genClassGeneratorAdapter;
        }

        @Override
        public Adapter createGenEnumAdapter() {
            if (genEnumGeneratorAdapter == null) {
                genEnumGeneratorAdapter = new GenEnumGeneratorAdapter(this) {
                    @Override
                    protected void createImportManager(String packageName, String className) {
                        importManager = createLoopholeImportManager(packageName, className, generatingObject);
                    }
                };
            }
            return genEnumGeneratorAdapter;
        }

        @Override
        public Adapter createGenModelAdapter() {
            if (genModelGeneratorAdapter == null) {
                genModelGeneratorAdapter = new GenModelGeneratorAdapter(this) {
                    @Override
                    protected void createImportManager(String packageName, String className) {
                        importManager = createLoopholeImportManager(packageName, className, generatingObject);
                    }
                };
            }
            return genModelGeneratorAdapter;
        }

        @Override
        public Adapter createGenPackageAdapter() {
            if (genPackageGeneratorAdapter == null) {
                genPackageGeneratorAdapter = new GenPackageGeneratorAdapter(this) {
                    @Override
                    protected void createImportManager(String packageName, String className) {
                        importManager = createLoopholeImportManager(packageName, className, generatingObject);
                    }

                    private JETEmitterDescriptor patchJetDescriptor(JETEmitterDescriptor descriptor) {
                        if (DEFAULT_IPAF_CLASS.equals(descriptor.className)) {
                            try {
                                //test if the class is available in a fragment, if not, we are working with an emf version that fixes known bugs.
                                Class<?> gen = Class.forName(PATCH_IPAF_CLASS, false, this.getClass().getClassLoader());
                                return new JETEmitterDescriptor(descriptor.templatePathName, gen.getName());
                            } catch (ClassNotFoundException cnfe) {
                                // No Patch
                            }
                        }
                        return descriptor;
                    }

                    @Override
                    protected JETEmitterDescriptor[] getJETEmitterDescriptors() {
                        JETEmitterDescriptor[] descriptors = super.getJETEmitterDescriptors().clone();
                        for (int index = 0; index < descriptors.length; index++) {
                            descriptors[index] = patchJetDescriptor(descriptors[index]);
                        }
                        return descriptors;
                    }
                };
            }
            return genPackageGeneratorAdapter;
        }
    }

    protected class LoopholeImportManager extends ImportManager {
        
        private final LoopholeGenModelGeneratorAdapterFactory adapterFactory;
        
        public LoopholeImportManager(String compilationUnitPackage, LoopholeGenModelGeneratorAdapterFactory adapterFactory) {
            super(compilationUnitPackage);
            this.adapterFactory = adapterFactory;
        }

        @Override
        public String getImportedName(String importQualifiedName, boolean autoImport) {
            String customImport = getModelImportedName(importQualifiedName);
            if (customImport == null) {
                customImport = getEditImportedName(importQualifiedName);
            }

            String qualifiedName = customImport != null ? customImport : importQualifiedName;
            return super.getImportedName(qualifiedName, autoImport);
        }

        protected String getCustomImportedName(String importQualifiedName, CustomClassCall call, Map<String, String> qnames) {
            String result = qnames.get(importQualifiedName);
            if (result == null) {
                return null;
            }
            URI classSourcePath = createURI(call.getCustomDirectory(LoopholeGeneratorAdapterDescriptor.this), result);
            boolean exists = URIConverter.INSTANCE.exists(classSourcePath, null);
            if (!exists) {
                if (!call.isGenerateStub(LoopholeGeneratorAdapterDescriptor.this)) {
                    return null;
                }
                call.generateStub(LoopholeGeneratorAdapterDescriptor.this, importQualifiedName, result, classSourcePath);
            }
            return result;
        }            
        
        protected String getModelImportedName(String importQualifiedName) {
            return getCustomImportedName(importQualifiedName, MODEL_CALL, adapterFactory.modelQNameToCustomQName);
        }

        protected String getEditImportedName(String importQualifiedName) {
            return getCustomImportedName(importQualifiedName, EDIT_CALL, adapterFactory.editQNameToCustomQName);
        }

        protected URI createURI(String path, String customImportQualifiedName) {
            return URI.createURI(path+"/"+customImportQualifiedName.replace('.', '/')+".java");
        }
    }
}
