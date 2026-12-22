package com.sampullara.pingcap;

import com.google.protobuf.ByteString;
import com.google.protobuf.Descriptors.EnumValueDescriptor;
import com.google.protobuf.Descriptors.FieldDescriptor;
import com.google.protobuf.ExtensionRegistry;
import com.google.protobuf.Message;
import com.google.protobuf.Parser;
import junit.framework.TestCase;

/**
 * Characterization of generated protobuf messages: populate every field deterministically,
 * round-trip through the wire format, and record equality/size behaviour.
 */
public class ProtoCharacterizationTest extends TestCase {
  private static final String[] CLASSES = {
      "pdpb.Pdpb$Request", "pdpb.Pdpb$Response", "kvrpcpb.Kvrpcpb$Request", "kvrpcpb.Kvrpcpb$Response",
      "msgpb.Msgpb$Message", "errorpb.Errorpb$Error", "pdpb.Pdpb$RegionHeartbeatRequest",
      "eraftpb.Eraftpb$Message", "raft_cmdpb.RaftCmdpb$AdminRequest", "raft_cmdpb.RaftCmdpb$AdminResponse",
      "raft_serverpb.RaftServerpb$RaftMessage", "raft_cmdpb.RaftCmdpb$RaftCmdRequest",
      "raft_cmdpb.RaftCmdpb$RaftCmdResponse", "raft_cmdpb.RaftCmdpb$Request", "raft_cmdpb.RaftCmdpb$Response",
      "metapb.Metapb$Region", "coprocessor.Coprocessor$Request", "metapb.Metapb$Store",
      "pdpb.Pdpb$StoreStats", "mvccpb.Mvccpb$Meta", "raft_serverpb.RaftServerpb$RaftSnapshotData",
      "kvrpcpb.Kvrpcpb$CmdPrewriteRequest", "raft_cmdpb.RaftCmdpb$RaftRequestHeader",
      "coprocessor.Coprocessor$Response", "kvrpcpb.Kvrpcpb$CmdScanLockResponse", "kvrpcpb.Kvrpcpb$Context",
      "pdpb.Pdpb$Error", "kvrpcpb.Kvrpcpb$KeyError", "raft_cmdpb.RaftCmdpb$StatusRequest",
      "raft_cmdpb.RaftCmdpb$StatusResponse", "pdpb.Pdpb$PDMember"
  };

  private static Message.Builder newBuilder(Class<?> c) throws Exception {
    return (Message.Builder) c.getMethod("newBuilder").invoke(null);
  }

  private static Object value(FieldDescriptor f, int depth) throws Exception {
    switch (f.getJavaType()) {
      case INT: return 7;
      case LONG: return 42L;
      case FLOAT: return 1.5f;
      case DOUBLE: return 2.5d;
      case BOOLEAN: return true;
      case STRING: return "s-" + f.getName();
      case BYTE_STRING: return ByteString.copyFromUtf8("b-" + f.getName());
      case ENUM: {
        java.util.List<EnumValueDescriptor> vs = f.getEnumType().getValues();
        return vs.get(vs.size() - 1);
      }
      default: {
        return null;
      }
    }
  }

  private static Message.Builder fill(Message.Builder b, int depth) throws Exception {
    for (FieldDescriptor f : b.getDescriptorForType().getFields()) {
      Object v;
      if (f.getJavaType() == FieldDescriptor.JavaType.MESSAGE) {
        if (depth >= 2) continue;
        Message.Builder sub = b.newBuilderForField(f);
        v = fill(sub, depth + 1).buildPartial();
      } else {
        v = value(f, depth);
      }
      if (f.isRepeated()) {
        b.addRepeatedField(f, v);
      } else {
        b.setField(f, v);
      }
    }
    return b;
  }

  public void testRoundTripAllMessages() throws Exception {
    for (String name : CLASSES) {
      Class<?> c = Class.forName(name);
      Message m = fill(newBuilder(c), 0).buildPartial();
      byte[] bytes = m.toByteArray();
      assertTrue(name, bytes.length > 0);
      assertEquals(name, bytes.length, m.getSerializedSize());
      @SuppressWarnings("unchecked")
      Parser<Message> p = (Parser<Message>) c.getMethod("parser").invoke(null);
      Message parsed = p.parsePartialFrom(bytes, ExtensionRegistry.getEmptyRegistry());
      assertEquals(name, m, parsed);
      assertEquals(name, m.hashCode(), parsed.hashCode());
      assertEquals(name, m.toString(), parsed.toString());
      assertSame(name, c, parsed.getClass());
      // toBuilder round trip
      Message again = parsed.toBuilder().buildPartial();
      assertEquals(name, m, again);
      // clear yields default instance state
      Message cleared = parsed.toBuilder().clear().buildPartial();
      assertEquals(name, parsed.getDefaultInstanceForType(), cleared);
      assertEquals(name, 0, cleared.getSerializedSize());
    }
  }

  public void testDefaultInstancesDifferFromPopulated() throws Exception {
    for (String name : CLASSES) {
      Class<?> c = Class.forName(name);
      Message m = fill(newBuilder(c), 0).buildPartial();
      assertFalse(name, m.equals(m.getDefaultInstanceForType()));
      assertEquals(name, m.getDescriptorForType().getFullName(),
          m.getDefaultInstanceForType().getDescriptorForType().getFullName());
    }
  }

  public void testBuilderClearAndMergeFrom() throws Exception {
    for (String name : CLASSES) {
      Class<?> c = Class.forName(name);
      Message m = fill(newBuilder(c), 0).buildPartial();
      Message merged = newBuilder(c).mergeFrom(m).buildPartial();
      assertEquals(name, m, merged);
      Message.Builder cloneB = merged.toBuilder().clone();
      assertEquals(name, m, cloneB.buildPartial());
    }
  }

  public void testGoGoProtosDescriptor() throws Exception {
    Class<?> c = Class.forName("com.google.protobuf.GoGoProtos");
    Object fd = c.getMethod("getDescriptor").invoke(null);
    assertNotNull(fd);
    c.getMethod("registerAllExtensions", ExtensionRegistry.class)
        .invoke(null, ExtensionRegistry.newInstance());
  }
}
