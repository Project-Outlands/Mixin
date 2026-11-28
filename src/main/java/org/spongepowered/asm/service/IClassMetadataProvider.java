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
package org.spongepowered.asm.service;

import java.util.Map;

/**
 * Optional capability for a mixin service whose loader keeps an index of the
 * classes it can reach, typically because it has to walk every archive anyway to
 * discover mods.
 *
 * <p>A class is not necessarily readable through the bytecode provider when a
 * mixin targeting it is validated: on a legacy class loader the archives of the
 * mods being loaded are only added to the class path part way through startup.
 * Such a target used to be dropped for good, because its metadata could not be
 * read. This interface lets the service answer the questions which class
 * metadata consists of, without the class being reachable yet.</p>
 *
 * <p>What an index cannot provide is bytecode. Anything which needs the
 * instructions of a method must read the class for real, which is why the
 * resulting metadata carries no stack map frames; consumers holding the method
 * body recompute them.</p>
 *
 * <p>A service opts in by implementing this interface. Services which do not are
 * unaffected, and every method is keyed by internal name (slashes) and answers
 * {@code null} for a class the index does not know.</p>
 */
public interface IClassMetadataProvider {

    /**
     * Header of an indexed class, ie. the parts of the class file which are not
     * members and not in the {@code InnerClasses} attribute.
     *
     * @param internalName class name in internal form
     * @param classVersion major class file version
     * @param superName superclass in internal form, null for {@code Object}
     * @param access access flags exactly as in the class file
     * @param interfaces directly implemented interfaces, in internal form
     */
    public record Header(String internalName, int classVersion, String superName, int access, String[] interfaces) {
    }

    /**
     * One indexed field or method.
     *
     * @param name member name
     * @param descriptor member descriptor
     * @param access access flags as in the class file
     * @param method true for a method, false for a field
     */
    public record Member(String name, String descriptor, int access, boolean method) {
    }

    /**
     * The parts of a member which are not in its name, descriptor and flags.
     *
     * @param signature generic signature, or null
     * @param exceptions checked exceptions, or null
     * @param constantValue the {@code ConstantValue} of a field, or null
     */
    public record MemberDetail(String signature, String[] exceptions, String constantValue) {
    }

    /**
     * The class' own entry in its {@code InnerClasses} attribute. A class file's
     * own access flags carry neither {@code ACC_STATIC} nor {@code ACC_PRIVATE},
     * so this is the only place those exist.
     *
     * @param outer the declaring class, null for a local or anonymous class
     * @param innerName the source name, null for an anonymous class
     * @param access access flags from the inner class entry
     */
    public record Inner(String outer, String innerName, int access) {
    }

    /**
     * The {@code EnclosingMethod} attribute, which local and anonymous classes
     * carry.
     *
     * @param owner the enclosing class
     * @param name the enclosing method, null when the class was declared in an initialiser
     * @param descriptor that method's descriptor, null together with {@code name}
     */
    public record Enclosing(String owner, String name, String descriptor) {
    }

    /**
     * The parts of a class which are neither in its header nor in its member
     * table.
     *
     * @param signature generic signature, or null
     * @param inner the class' own inner class entry, or null
     * @param enclosing the enclosing method, or null
     * @param sourceFile the source file name, or null
     * @param members member details, keyed by {@link #memberKey}
     */
    public record Detail(String signature, Inner inner, Enclosing enclosing, String sourceFile,
            Map<String, MemberDetail> members) {
    }

    /**
     * The key member details are stored under: a field needs only its name, a
     * method needs its descriptor because that is what tells an overload apart.
     *
     * @param member member to build a key for
     * @return detail key of the member
     */
    public static String memberKey(Member member) {
        return member.method() ? member.name() + member.descriptor() : member.name();
    }

    /**
     * Read the header of an indexed class.
     *
     * @param internalName class name in internal form
     * @return class header, or null when the index does not know the class
     */
    public Header getClassHeader(String internalName);

    /**
     * Read the members of an indexed class.
     *
     * @param internalName class name in internal form
     * @return members of the class, empty when it has none or is unknown
     */
    public Member[] getClassMembers(String internalName);

    /**
     * Read the remaining detail of an indexed class.
     *
     * @param internalName class name in internal form
     * @return class detail, or null when the index cannot provide it
     */
    public Detail getClassDetail(String internalName);

}
