/*
 * This file is part of Mixin, licensed under the MIT License (MIT).
 *
 * Copyright (c) SpongePowered <https://www.spongepowered.org>
 * Copyright (c) contributors
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package org.spongepowered.asm.mixin.transformer;

import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InnerClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.service.IClassMetadataProvider;
import org.spongepowered.asm.service.IClassMetadataProvider.Detail;
import org.spongepowered.asm.service.IClassMetadataProvider.Enclosing;
import org.spongepowered.asm.service.IClassMetadataProvider.Header;
import org.spongepowered.asm.service.IClassMetadataProvider.Inner;
import org.spongepowered.asm.service.IClassMetadataProvider.Member;
import org.spongepowered.asm.service.IClassMetadataProvider.MemberDetail;
import org.spongepowered.asm.service.IMixinService;
import org.spongepowered.asm.service.MixinService;

/**
 * Builds a class node from the metadata a service can expose through
 * {@link IClassMetadataProvider}, for classes whose bytecode is not readable
 * yet.
 *
 * <p>{@link ClassInfo} reads a class node's header, its fields and methods (name,
 * descriptor, flags) and its generic signatures, and never looks at
 * instructions. Everything in that list can come from an index, which is what
 * lets a mixin whose target is not on the class path yet still be validated.
 * The one thing an index cannot provide is a method body, so the resulting node
 * carries no stack map frames; see {@link ClassInfo#gatherFrames}.</p>
 */
final class ScannedClassNode {

    private ScannedClassNode() {
    }

    /**
     * Build a class node for the supplied class from the current service's
     * index, if that service has one and it knows the class.
     *
     * @param internalName class name in internal form
     * @return a class node without bytecode, or null when none can be built
     */
    static ClassNode synthesize(String internalName) {
        IMixinService service = MixinService.getService();
        if (!(service instanceof IClassMetadataProvider)) {
            return null;
        }
        return ScannedClassNode.of((IClassMetadataProvider) service, internalName);
    }

    /**
     * Build a class node for the supplied class from the supplied index.
     *
     * @param provider index to read from
     * @param internalName class name in internal form
     * @return a class node without bytecode, or null when the index does not know the class
     */
    static ClassNode of(IClassMetadataProvider provider, String internalName) {
        Header header = provider.getClassHeader(internalName);
        if (header == null) {
            return null;
        }

        ClassNode classNode = new ClassNode();
        classNode.name = header.internalName();
        classNode.version = header.classVersion();
        classNode.access = header.access();
        classNode.superName = header.superName();
        if (header.interfaces() != null) {
            for (String iface : header.interfaces()) {
                classNode.interfaces.add(iface);
            }
        }

        Detail detail = provider.getClassDetail(internalName);
        if (detail != null) {
            classNode.signature = detail.signature();
            classNode.sourceFile = detail.sourceFile();
            if (detail.inner() != null) {
                Inner inner = detail.inner();
                classNode.innerClasses.add(new InnerClassNode(classNode.name, inner.outer(), inner.innerName(), inner.access()));
            }
            if (detail.enclosing() != null) {
                Enclosing enclosing = detail.enclosing();
                classNode.outerClass = enclosing.owner();
                classNode.outerMethod = enclosing.name();
                classNode.outerMethodDesc = enclosing.descriptor();
            }
        }

        for (Member member : provider.getClassMembers(internalName)) {
            MemberDetail memberDetail = detail == null || detail.members() == null ? null
                    : detail.members().get(IClassMetadataProvider.memberKey(member));
            if (member.method()) {
                classNode.methods.add(new MethodNode(member.access(), member.name(), member.descriptor(),
                        memberDetail == null ? null : memberDetail.signature(),
                        memberDetail == null ? null : memberDetail.exceptions()));
            } else {
                classNode.fields.add(new FieldNode(member.access(), member.name(), member.descriptor(),
                        memberDetail == null ? null : memberDetail.signature(),
                        memberDetail == null ? null : memberDetail.constantValue()));
            }
        }

        return classNode;
    }

}
