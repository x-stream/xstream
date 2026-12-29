/*
 * Copyright (C) 2026 XStream Committers.
 * All rights reserved.
 *
 * The software in this package is published under the terms of the BSD
 * style license a copy of which has been included with this distribution in
 * the LICENSE.txt file.
 */
package com.thoughtworks.xstream.core;

import java.io.StringWriter;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.converters.Converter;
import com.thoughtworks.xstream.converters.ConverterLookup;
import com.thoughtworks.xstream.converters.MarshallingContext;
import com.thoughtworks.xstream.converters.UnmarshallingContext;
import com.thoughtworks.xstream.io.HierarchicalStreamReader;
import com.thoughtworks.xstream.io.HierarchicalStreamWriter;
import com.thoughtworks.xstream.io.path.Path;
import com.thoughtworks.xstream.io.xml.DomDriver;
import com.thoughtworks.xstream.io.xml.PrettyPrintWriter;
import com.thoughtworks.xstream.mapper.ClassAliasingMapper;
import com.thoughtworks.xstream.mapper.DefaultMapper;

import junit.framework.TestCase;


public class ReferenceLookupTest extends TestCase {

    private static class Item {
    }

    public void testMissingIdReference() {
        assertNull(lookupReference(true, false));
    }

    public void testExistingIdReference() {
        assertEquals("1", lookupReference(true, true));
    }

    public void testMissingXPathReference() {
        assertNull(lookupReference(false, false));
    }

    public void testExistingXPathReference() {
        assertEquals(new Path("/item"), lookupReference(false, true));
    }

    public void testLookupReferenceThroughXStreamIdMode() {
        assertLookupThroughXStream(XStream.ID_REFERENCES, "1");
    }

    public void testLookupReferenceThroughXStreamXPathMode() {
        assertLookupThroughXStream(XStream.XPATH_RELATIVE_REFERENCES, new Path("/item"));
    }

    private void assertLookupThroughXStream(final int mode, final Object expectedKey) {
        final XStream xstream = new XStream(new DomDriver());
        xstream.setMode(mode);
        xstream.alias("item", Item.class);
        final Item item = new Item();
        final Item unknown = new Item();
        final Object[] result = new Object[]{new Object(), new Object()};
        xstream.registerConverter(new Converter() {

            @Override
            public boolean canConvert(final Class<?> type) {
                return type == Item.class;
            }

            @Override
            public void marshal(final Object source, final HierarchicalStreamWriter writer,
                    final MarshallingContext context) {
                final ReferencingMarshallingContext<?> references = (ReferencingMarshallingContext<?>)context;
                result[0] = references.lookupReference(source);
                result[1] = references.lookupReference(unknown);
            }

            @Override
            public Object unmarshal(final HierarchicalStreamReader reader, final UnmarshallingContext context) {
                throw new UnsupportedOperationException();
            }
        });
        final String expectedXml = mode == XStream.ID_REFERENCES ? "<item id=\"1\"/>" : "<item/>";
        assertEquals(expectedXml, xstream.toXML(item));
        assertEquals(expectedKey, result[0]);
        assertNull(result[1]);
    }

    private Object lookupReference(final boolean byId, final boolean existing) {
        final Object[] result = new Object[]{new Object()};
        final Item item = new Item();
        final Item target = existing ? item : new Item();
        final Converter converter = new Converter() {

            @Override
            public boolean canConvert(final Class<?> type) {
                return type == Item.class;
            }

            @Override
            public void marshal(final Object source, final HierarchicalStreamWriter writer,
                    final MarshallingContext context) {
                result[0] = ((ReferencingMarshallingContext<?>)context).lookupReference(target);
            }

            @Override
            public Object unmarshal(final HierarchicalStreamReader reader, final UnmarshallingContext context) {
                throw new UnsupportedOperationException();
            }
        };
        final ConverterLookup lookup = type -> converter;
        final ClassAliasingMapper mapper = new ClassAliasingMapper(
            new DefaultMapper(new ClassLoaderReference(getClass().getClassLoader())));
        mapper.addClassAlias("item", Item.class);
        final HierarchicalStreamWriter writer = new PrettyPrintWriter(new StringWriter());
        final TreeMarshaller marshaller = byId
            ? new ReferenceByIdMarshaller(writer, lookup, mapper)
            : new ReferenceByXPathMarshaller(writer, lookup, mapper, ReferenceByXPathMarshallingStrategy.ABSOLUTE);
        marshaller.start(item, null);
        return result[0];
    }
}
