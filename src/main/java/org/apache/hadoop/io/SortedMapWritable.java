// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.io;

import java.io.DataOutput;
import java.io.IOException;
import org.apache.hadoop.util.ReflectionUtils;
import java.io.DataInput;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.Comparator;
import java.util.TreeMap;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;
import java.util.SortedMap;

@InterfaceAudience.Public
@InterfaceStability.Stable
public class SortedMapWritable extends AbstractMapWritable implements SortedMap<WritableComparable, Writable>
{
    private SortedMap<WritableComparable, Writable> instance;
    
    public SortedMapWritable() {
        this.instance = new TreeMap<WritableComparable, Writable>();
    }
    
    public SortedMapWritable(final SortedMapWritable other) {
        this();
        this.copy(other);
    }
    
    @Override
    public Comparator<? super WritableComparable> comparator() {
        return null;
    }
    
    @Override
    public WritableComparable firstKey() {
        return this.instance.firstKey();
    }
    
    @Override
    public SortedMap<WritableComparable, Writable> headMap(final WritableComparable toKey) {
        return (SortedMap<WritableComparable, Writable>)this.instance.headMap(toKey);
    }
    
    @Override
    public WritableComparable lastKey() {
        return this.instance.lastKey();
    }
    
    @Override
    public SortedMap<WritableComparable, Writable> subMap(final WritableComparable fromKey, final WritableComparable toKey) {
        return (SortedMap<WritableComparable, Writable>)this.instance.subMap(fromKey, toKey);
    }
    
    @Override
    public SortedMap<WritableComparable, Writable> tailMap(final WritableComparable fromKey) {
        return (SortedMap<WritableComparable, Writable>)this.instance.tailMap(fromKey);
    }
    
    @Override
    public void clear() {
        this.instance.clear();
    }
    
    @Override
    public boolean containsKey(final Object key) {
        return this.instance.containsKey(key);
    }
    
    @Override
    public boolean containsValue(final Object value) {
        return this.instance.containsValue(value);
    }
    
    @Override
    public Set<Map.Entry<WritableComparable, Writable>> entrySet() {
        return (Set<Map.Entry<WritableComparable, Writable>>)this.instance.entrySet();
    }
    
    @Override
    public Writable get(final Object key) {
        return this.instance.get(key);
    }
    
    @Override
    public boolean isEmpty() {
        return this.instance.isEmpty();
    }
    
    @Override
    public Set<WritableComparable> keySet() {
        return (Set<WritableComparable>)this.instance.keySet();
    }
    
    @Override
    public Writable put(final WritableComparable key, final Writable value) {
        this.addToMap(key.getClass());
        this.addToMap(value.getClass());
        return this.instance.put(key, value);
    }
    
    @Override
    public void putAll(final Map<? extends WritableComparable, ? extends Writable> t) {
        for (final Map.Entry<? extends WritableComparable, ? extends Writable> e : t.entrySet()) {
            this.put((WritableComparable)e.getKey(), (Writable)e.getValue());
        }
    }
    
    @Override
    public Writable remove(final Object key) {
        return this.instance.remove(key);
    }
    
    @Override
    public int size() {
        return this.instance.size();
    }
    
    @Override
    public Collection<Writable> values() {
        return this.instance.values();
    }
    
    @Override
    public void readFields(final DataInput in) throws IOException {
        super.readFields(in);
        for (int entries = in.readInt(), i = 0; i < entries; ++i) {
            final WritableComparable key = ReflectionUtils.newInstance(this.getClass(in.readByte()), this.getConf());
            key.readFields(in);
            final Writable value = ReflectionUtils.newInstance(this.getClass(in.readByte()), this.getConf());
            value.readFields(in);
            this.instance.put(key, value);
        }
    }
    
    @Override
    public void write(final DataOutput out) throws IOException {
        super.write(out);
        out.writeInt(this.instance.size());
        for (final Map.Entry<WritableComparable, Writable> e : this.instance.entrySet()) {
            out.writeByte(this.getId(e.getKey().getClass()));
            e.getKey().write(out);
            out.writeByte(this.getId(e.getValue().getClass()));
            e.getValue().write(out);
        }
    }
    
    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj instanceof SortedMapWritable) {
            final Map map = (Map)obj;
            return this.size() == map.size() && this.entrySet().equals(map.entrySet());
        }
        return false;
    }
    
    @Override
    public int hashCode() {
        return this.instance.hashCode();
    }
}
