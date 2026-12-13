package com.drinfonty.proceduralmotion.client.mixin;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Architecture test (modeled on RedFX) verifying that no client mixin injects into a common/shared
 * Minecraft class without calling {@code isClientSide()}.
 */
class ClientMixinServerSafetyTest {

	@Test
	void testCommonMixinsGuardAgainstServerThreadExecution() throws Exception {
		ClassLoader cl = getClass().getClassLoader();
		InputStream is = cl.getResourceAsStream("proceduralmotion.client.mixins.json");
		if (is == null) {
			throw new IllegalStateException("Could not find proceduralmotion.client.mixins.json on test classpath");
		}

		JsonObject json = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
		String pkg = json.get("package").getAsString();
		JsonArray clientMixins = json.getAsJsonArray("client");

		List<String> violations = new ArrayList<>();

		for (JsonElement el : clientMixins) {
			String mixinSimpleName = el.getAsString();
			String fullClassName = pkg + "." + mixinSimpleName;

			try (InputStream classStream = cl.getResourceAsStream(fullClassName.replace('.', '/') + ".class")) {
				if (classStream == null) {
					continue;
				}
				byte[] classBytes = classStream.readAllBytes();
				ClassFileInfo info = parseClassFile(classBytes);

				for (String target : info.mixinTargets) {
					if (!isClientOnlyClass(target)) {
						for (MethodInfo method : info.injectedMethods) {
							if (!method.invokesIsClientSide) {
								violations.add(String.format(
										"Mixin '%s#%s' targets common class '%s' without calling 'isClientSide()'!",
										fullClassName, method.name, target
								));
							}
						}
					}
				}
			}
		}

		assertTrue(violations.isEmpty(),
				"Found client mixins targeting common classes without isClientSide() checks:\n"
						+ String.join("\n", violations));
	}

	private static boolean isClientOnlyClass(String className) {
		return className.startsWith("net.minecraft.client.")
				|| className.startsWith("net/minecraft/client/");
	}

	static class MethodInfo {
		String name;
		boolean invokesIsClientSide;
	}

	static class ClassFileInfo {
		List<String> mixinTargets = new ArrayList<>();
		List<MethodInfo> injectedMethods = new ArrayList<>();
	}

	private static ClassFileInfo parseClassFile(byte[] bytes) throws Exception {
		ClassFileInfo info = new ClassFileInfo();
		DataInputStream dis = new DataInputStream(new ByteArrayInputStream(bytes));
		int magic = dis.readInt();
		if (magic != 0xCAFEBABE) {
			throw new IllegalArgumentException("Invalid class file magic: " + Integer.toHexString(magic));
		}
		dis.readUnsignedShort(); // minor
		dis.readUnsignedShort(); // major

		int cpCount = dis.readUnsignedShort();
		Object[] cp = new Object[cpCount];

		for (int i = 1; i < cpCount; i++) {
			int tag = dis.readUnsignedByte();
			switch (tag) {
				case 1 -> cp[i] = dis.readUTF();
				case 3, 4 -> dis.readInt();
				case 5, 6 -> {
					dis.readLong();
					i++;
				}
				case 7, 8, 16, 19, 20 -> cp[i] = dis.readUnsignedShort();
				case 9, 10, 11, 12, 17, 18 -> cp[i] = new int[]{dis.readUnsignedShort(), dis.readUnsignedShort()};
				case 15 -> {
					dis.readByte();
					dis.readUnsignedShort();
				}
				default -> {
				}
			}
		}

		java.util.function.Function<Integer, String> getUtf8 = idx ->
				(idx != null && idx > 0 && idx < cp.length && cp[idx] instanceof String s) ? s : "";

		java.util.function.Function<Integer, String> getMethodName = idx -> {
			if (idx != null && idx > 0 && idx < cp.length && cp[idx] instanceof int[] parts) {
				int natIdx = parts[1];
				if (natIdx > 0 && natIdx < cp.length && cp[natIdx] instanceof int[] nat) {
					return getUtf8.apply(nat[0]);
				}
			}
			return "";
		};

		dis.readUnsignedShort(); // access_flags
		dis.readUnsignedShort(); // this_class
		dis.readUnsignedShort(); // super_class
		int interfacesCount = dis.readUnsignedShort();
		for (int i = 0; i < interfacesCount; i++) {
			dis.readUnsignedShort();
		}

		int fieldsCount = dis.readUnsignedShort();
		for (int i = 0; i < fieldsCount; i++) {
			dis.readUnsignedShort();
			dis.readUnsignedShort();
			dis.readUnsignedShort();
			int attrCount = dis.readUnsignedShort();
			for (int a = 0; a < attrCount; a++) {
				dis.readUnsignedShort();
				dis.skipBytes(dis.readInt());
			}
		}

		int methodsCount = dis.readUnsignedShort();
		for (int i = 0; i < methodsCount; i++) {
			dis.readUnsignedShort();
			String methodName = getUtf8.apply(dis.readUnsignedShort());
			dis.readUnsignedShort();

			boolean isInject = false;
			boolean callsIsClientSide = false;

			int attrCount = dis.readUnsignedShort();
			for (int a = 0; a < attrCount; a++) {
				String attrName = getUtf8.apply(dis.readUnsignedShort());
				byte[] attrData = new byte[dis.readInt()];
				dis.readFully(attrData);

				if ("RuntimeVisibleAnnotations".equals(attrName) || "RuntimeInvisibleAnnotations".equals(attrName)) {
					String attrStr = new String(attrData, StandardCharsets.ISO_8859_1);
					if (attrStr.contains("Lorg/spongepowered/asm/mixin/injection/Inject;")) {
						isInject = true;
					}
				} else if ("Code".equals(attrName)) {
					DataInputStream codeDis = new DataInputStream(new ByteArrayInputStream(attrData));
					codeDis.readUnsignedShort();
					codeDis.readUnsignedShort();
					int codeLen = codeDis.readInt();
					byte[] code = new byte[codeLen];
					codeDis.readFully(code);

					for (int c = 0; c < codeLen - 2; c++) {
						int opcode = code[c] & 0xFF;
						if (opcode >= 0xB6 && opcode <= 0xB9) {
							int methodRefIdx = ((code[c + 1] & 0xFF) << 8) | (code[c + 2] & 0xFF);
							String invokedName = getMethodName.apply(methodRefIdx);
							if (invokedName.contains("isClientSide")) {
								callsIsClientSide = true;
							}
						}
					}
				}
			}

			if (isInject) {
				MethodInfo mi = new MethodInfo();
				mi.name = methodName;
				mi.invokesIsClientSide = callsIsClientSide;
				info.injectedMethods.add(mi);
			}
		}

		int classAttrCount = dis.readUnsignedShort();
		for (int a = 0; a < classAttrCount; a++) {
			String attrName = getUtf8.apply(dis.readUnsignedShort());
			byte[] attrData = new byte[dis.readInt()];
			dis.readFully(attrData);

			if ("RuntimeVisibleAnnotations".equals(attrName) || "RuntimeInvisibleAnnotations".equals(attrName)) {
				// Parse @Mixin target class descriptors from annotation bytes
				String attrStr = new String(attrData, StandardCharsets.ISO_8859_1);
				if (attrStr.contains("Lorg/spongepowered/asm/mixin/Mixin;")) {
					for (int i = 1; i < cpCount; i++) {
						if (cp[i] instanceof String utf && utf.startsWith("Lnet/minecraft/") && utf.endsWith(";")) {
							String norm = utf.substring(1, utf.length() - 1).replace('/', '.');
							if (!norm.startsWith("net.minecraft.client.")) {
								// Only treat as mixin target if it's not a parameter/field type —
								// check against known Mixin target patterns (skipping method descriptors)
								if (!norm.contains("(")) {
									// Verify this class is actually a @Mixin target by checking annotation data
									if (attrStr.contains(utf)) {
										info.mixinTargets.add(norm);
									}
								}
							}
						}
					}
				}
			}
		}

		return info;
	}
}
