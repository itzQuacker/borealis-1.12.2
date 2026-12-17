package net.lax1dude.eaglercraft.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.lax1dude.eaglercraft.EaglercraftVersion;
import net.lax1dude.eaglercraft.Filesystem;
import net.lax1dude.eaglercraft.KeyboardConstants;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSExceptions;
import org.teavm.jso.JSObject;
import org.teavm.jso.JSProperty;
import org.teavm.jso.browser.Window;
import org.teavm.jso.core.JSString;
import org.teavm.jso.dom.css.CSSStyleDeclaration;
import org.teavm.jso.dom.events.Event;
import org.teavm.jso.dom.events.EventListener;
import org.teavm.jso.dom.events.MessageEvent;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLElement;
import org.teavm.jso.dom.xml.Element;
import org.teavm.jso.dom.xml.Node;
import org.teavm.jso.dom.xml.NodeList;
import org.teavm.jso.typedarrays.ArrayBuffer;
import org.teavm.jso.webgl.WebGLFramebuffer;
import org.teavm.platform.Platform;
import org.teavm.platform.PlatformRunnable;

import com.google.common.collect.Collections2;
import com.google.common.collect.Iterators;
import com.google.common.collect.Sets;
import com.jcraft.jzlib.Deflater;
import com.jcraft.jzlib.DeflaterOutputStream;
import com.jcraft.jzlib.GZIPInputStream;
import com.jcraft.jzlib.GZIPOutputStream;
import com.jcraft.jzlib.Inflater;
import com.jcraft.jzlib.InflaterInputStream;

import net.lax1dude.eaglercraft.internal.buffer.ByteBuffer;
import net.lax1dude.eaglercraft.internal.buffer.EaglerArrayBufferAllocator;
import net.lax1dude.eaglercraft.internal.buffer.FloatBuffer;
import net.lax1dude.eaglercraft.internal.buffer.IntBuffer;
import net.lax1dude.eaglercraft.internal.teavm.ES6ShimStatus;
import net.lax1dude.eaglercraft.internal.teavm.EarlyLoadScreen;
import net.lax1dude.eaglercraft.internal.teavm.EnumES6ShimStatus;
import net.lax1dude.eaglercraft.internal.teavm.EnumES6Shims;
import net.lax1dude.eaglercraft.internal.teavm.ImmediateContinue;
import net.lax1dude.eaglercraft.internal.teavm.MessageChannel;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMBlobURLManager;
import net.lax1dude.eaglercraft.internal.teavm.ClientMain;
import net.lax1dude.eaglercraft.internal.teavm.DebugConsoleWindow;
import net.lax1dude.eaglercraft.internal.teavm.EPKDownloadHelper;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMClientConfigAdapter;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMDataURLManager;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMFetchJS;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMRuntimeDeobfuscator;
import net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils;
import net.lax1dude.eaglercraft.internal.teavm.VisualViewport;
import net.lax1dude.eaglercraft.internal.teavm.WebGL2RenderingContext;
import net.lax1dude.eaglercraft.internal.teavm.WebGLBackBuffer;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.lax1dude.eaglercraft.minecraft.EaglerFolderResourcePack;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;

/**
 * Copyright (c) 2022-2024 lax1dude. All Rights Reserved.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED.
 * IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT,
 * INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT
 * NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY,
 * WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 * 
 */
public class PlatformRuntime {
	
	static final Logger logger = LogManager.getLogger("BrowserRuntime");

	public static Window win = null;
	public static HTMLDocument doc = null;
	public static HTMLElement root = null;
	public static HTMLElement parent = null;
	public static HTMLCanvasElement canvas = null;
	public static WebGL2RenderingContext webgl = null;
	public static boolean webglExperimental = false;
	
	private static String windowMessagePostOrigin = null;
	private static EventListener<MessageEvent> windowMessageListener = null;
	
	static WebGLFramebuffer mainFramebuffer = null;

	static boolean useDelayOnSwap = false;
	static boolean immediateContinueSupport = false;
	static MessageChannel immediateContinueChannel = null;
	static Runnable currentMsgChannelContinueHack = null;
	static ImmediateContinue currentLegacyContinueHack = null;
	private static final Object immediateContLock = new Object();

	static boolean hasFetchSupport = false;
	static boolean hasDataURLSupport = false;

	static boolean useVisualViewport = false;

	public static boolean isDeobfStackTraces = true;

	private static final JSObject steadyTimeFunc = getSteadyTimeFunc();

	@JSBody(params = { }, script = "return ((typeof performance !== \"undefined\") && (typeof performance.now === \"function\"))"
			+ "? performance.now.bind(performance)"
			+ ": (function(epochStart){ return function() { return Date.now() - epochStart; }; })(Date.now());")
	private static native JSObject getSteadyTimeFunc();

	private static interface WebGLContextEvent extends Event {
		@JSProperty
		String getStatusMessage();
	}

	public static void create() {
		win = Window.current();
		doc = win.getDocument();
		DebugConsoleWindow.initialize(win);
		PlatformApplication.setMCServerWindowGlobal(null);
		
		ES6ShimStatus shimStatus = ES6ShimStatus.getRuntimeStatus();
		if(shimStatus != null) {
			EnumES6ShimStatus stat = shimStatus.getStatus();
			switch(stat) {
			case STATUS_ERROR:
			case STATUS_DISABLED_ERRORS:
				logger.error("ES6 Shim Status: {}", stat.statusDesc);
				break;
			case STATUS_ENABLED_ERRORS:
				logger.error("ES6 Shim Status: {}", stat.statusDesc);
				dumpShims(shimStatus.getShims());
				break;
			case STATUS_DISABLED:
			case STATUS_NOT_PRESENT:
				logger.info("ES6 Shim Status: {}", stat.statusDesc);
				break;
			case STATUS_ENABLED:
				logger.info("ES6 Shim Status: {}", stat.statusDesc);
				dumpShims(shimStatus.getShims());
				break;
			default:
				break;
			}
		}
		
		TeaVMBlobURLManager.initialize();
		
		logger.info("Creating main game canvas");
		
		root = doc.getElementById(ClientMain.configRootElementId);
		if(root == null) {
			throw new RuntimeInitializationFailureException("Root element \"" + ClientMain.configRootElementId + "\" was not found in this document!");
		}
		
		root.getClassList().add("_eaglercraftX_root_element");
		
		Node nodeler;
		while((nodeler = root.getLastChild()) != null && TeaVMUtils.isTruthy(nodeler)) {
			root.removeChild(nodeler);
		}

		CSSStyleDeclaration style = root.getStyle();
		style.setProperty("overflow", "hidden");

		TeaVMClientConfigAdapter teavmCfg = (TeaVMClientConfigAdapter) getClientConfigAdapter();
		boolean isEmbeddedInBody = root.getTagName().equalsIgnoreCase("body");
		if (teavmCfg.isAutoFixLegacyStyleAttrTeaVM() && isEmbeddedInBody) {
			String originalW = style.getPropertyValue("width");
			String originalH = style.getPropertyValue("height");
			if("100vw".equals(originalW) && "100vh".equals(originalH)) {
				logger.info("Note: Retroactively patching style attributes on <body>");
				NodeList<Element> nl = doc.getElementsByTagName("html");
				if(nl.getLength() > 0) {
					CSSStyleDeclaration htmlDecl = ((HTMLElement)nl.get(0)).getStyle();
					htmlDecl.setProperty("width", "100%");
					htmlDecl.setProperty("height", "100%");
					htmlDecl.setProperty("background-color", "black");
				}else {
					logger.warn("Could not find <html> tag!");
				}
				style.setProperty("width", "100%");
				style.setProperty("height", "100%");
				style.setProperty("background-color", "black");
			}
			HTMLElement viewportTag = doc.querySelector("meta[name=viewport]");
			if(viewportTag != null) {
				String cont = viewportTag.getAttribute("content");
				if(cont != null) {
					Set<String> oldTokens = Sets.newHashSet(Iterators.transform(Iterators.forArray(cont.split(",")), String::trim));
					Set<String> tokens = new HashSet<>();
					for(String str : oldTokens) {
						if (!(str.startsWith("width=") || str.startsWith("initial-scale=")
								|| str.startsWith("minimum-scale=") || str.startsWith("maximum-scale="))) {
							tokens.add(str);
						}
					}
					tokens.add("width=device-width");
					tokens.add("initial-scale=1.0");
					tokens.add("minimum-scale=1.0");
					tokens.add("maximum-scale=1.0");
					if(!tokens.equals(oldTokens)) {
						logger.info("Note: Retroactively patching viewport <meta> tag");
						viewportTag.setAttribute("content", String.join(", ", tokens));
					}
				}
			}
		}

		useDelayOnSwap = teavmCfg.isUseDelayOnSwapTeaVM();

		parent = doc.createElement("div");
		parent.getClassList().add("_eaglercraftX_wrapper_element");
		style = parent.getStyle();
		style.setProperty("position", "relative");
		style.setProperty("width", "100%");
		style.setProperty("height", "100%");
		style.setProperty("overflow", "hidden");
		root.appendChild(parent);
		ClientMain.configRootElement = parent; // hack

		try {
			Thread.sleep(10l);
		} catch (InterruptedException e) {
		}

		useVisualViewport = false;
		if(teavmCfg.isUseVisualViewportTeaVM()) {
			if(isVisualViewportSupported()) {
				if(isEmbeddedInBody) {
					useVisualViewport = true;
				}else {
					HTMLElement bodyTag = doc.getBody();
					if (Math.abs(bodyTag.getClientWidth() - parent.getClientWidth()) <= 10
							&& Math.abs(bodyTag.getClientHeight() - parent.getClientHeight()) <= 10) {
						useVisualViewport = true;
					}
				}
			}
			if(useVisualViewport) {
				logger.info("Note: Detected game is embedded in body, some screens may be resized to window.visualViewport instead for a better mobile experience");
			}
		}
		
		ByteBuffer endiannessTestBytes = allocateByteBuffer(4);
		try {
			endiannessTestBytes.asIntBuffer().put(0x6969420);
			if (((endiannessTestBytes.get(0) & 0xFF) | ((endiannessTestBytes.get(1) & 0xFF) << 8)
					| ((endiannessTestBytes.get(2) & 0xFF) << 16) | ((endiannessTestBytes.get(3) & 0xFF) << 24)) != 0x6969420) {
				throw new PlatformIncompatibleException("Big endian CPU detected! (somehow)");
			}else {
				logger.info("Endianness: this CPU is little endian");
			}
		}finally {
			freeByteBuffer(endiannessTestBytes);
		}
		
		double r = PlatformInput.renderRatio(PlatformInput.getDevicePixelRatio(win));
		int iw = parent.getClientWidth();
		int ih = parent.getClientHeight();
		int sw = (int)(r * iw);
		int sh = (int)(r * ih);
		int canvasW = sw;
		int canvasH = sh;
		
		canvas = (HTMLCanvasElement) doc.createElement("canvas");
		
		style = canvas.getStyle();
		canvas.getClassList().add("_eaglercraftX_canvas_element");
		style.setProperty("width", "100%");
		style.setProperty("height", "100%");
		style.setProperty("z-index", "1");
		style.setProperty("image-rendering", "pixelated");
		style.setProperty("touch-action", "pan-x pan-y");
		style.setProperty("-webkit-touch-callout", "none");
		style.setProperty("-webkit-tap-highlight-color", "rgba(255, 255, 255, 0)");

		canvas.setWidth(canvasW);
		canvas.setHeight(canvasH);
		
		parent.appendChild(canvas);
		
		try {
			win.addEventListener("message", windowMessageListener = new EventListener<MessageEvent>() {
				@Override
				public void handleEvent(MessageEvent evt) {
					handleWindowMessage(evt);
				}
			});
		}catch(Throwable t) {
			throw new RuntimeInitializationFailureException("Exception while registering window message event handlers", t);
		}
		
		checkImmediateContinueSupport();
		
		try {
			PlatformInput.initHooks(win, parent, canvas);
		}catch(Throwable t) {
			throw new RuntimeInitializationFailureException("Exception while registering window event handlers", t);
		}

		if(teavmCfg.isUseXHRFetchTeaVM()) {
			hasFetchSupport = false;
			logger.info("Note: Fetch has been disabled via eaglercraftXOpts, using XHR instead");
		}else {
			hasFetchSupport = TeaVMFetchJS.checkFetchSupport();
			if(!hasFetchSupport) {
				logger.error("Detected fetch as unsupported, using XHR instead!");
			}
		}

		hasDataURLSupport = TeaVMDataURLManager.checkDataURLSupport(hasFetchSupport);
		if(!hasDataURLSupport) {
			logger.error("Detected loading a data URL via fetch/XHR as unsupported!");
		}
		
		PlatformWebView.initRoot(win, parent);

		logger.info("Creating WebGL context");

		canvas.addEventListener("webglcontextcreationerror", new EventListener<WebGLContextEvent>() {
			@Override
			public void handleEvent(WebGLContextEvent evt) {
				try {
					logger.error("[WebGL Error]: {}", evt.getStatusMessage());
				}catch(Throwable t) {
				}
			}
		});

		int glesVer;
		boolean experimental = false;
		JSObject webgl_;
		if(teavmCfg.isForceWebGL2TeaVM()) {
			logger.info("Note: Forcing WebGL 2.0 context");
			glesVer = 300;
			webgl_ = canvas.getContext("webgl2", youEagler());
			if(webgl_ == null) {
				throw new PlatformIncompatibleException("WebGL 2.0 is not supported on this device!");
			}
		}else {
			if(teavmCfg.isForceWebGL1TeaVM()) {
				glesVer = 200;
				logger.info("Note: Forcing WebGL 1.0 context");
				webgl_ = canvas.getContext("webgl", youEagler());
				if(webgl_ == null) {
					if(teavmCfg.isAllowExperimentalWebGL1TeaVM()) {
						experimental = true;
						webgl_ = canvas.getContext("experimental-webgl", youEagler());
						if(webgl_ == null) {
							throw new PlatformIncompatibleException("WebGL is not supported on this device!");
						}else {
							experimentalWebGLAlert(win);
						}
					}else {
						throw new PlatformIncompatibleException("WebGL is not supported on this device!");
					}
				}
			}else {
				glesVer = 300;
				webgl_ = canvas.getContext("webgl2", youEagler());
				if(webgl_ == null) {
					glesVer = 200;
					webgl_ = canvas.getContext("webgl", youEagler());
					if(webgl_ == null) {
						if(teavmCfg.isAllowExperimentalWebGL1TeaVM()) {
							experimental = true;
							webgl_ = canvas.getContext("experimental-webgl", youEagler());
							if(webgl_ == null) {
								throw new PlatformIncompatibleException("WebGL is not supported on this device!");
							}else {
								experimentalWebGLAlert(win);
							}
						}else {
							throw new PlatformIncompatibleException("WebGL is not supported on this device!");
						}
					}
				}
			}
		}
		
		webgl = (WebGL2RenderingContext) webgl_;
		webglExperimental = experimental;
		PlatformOpenGL.setCurrentContext(glesVer, webgl);
		
		logger.info("OpenGL Version: {}", PlatformOpenGL._wglGetString(0x1F02));
		logger.info("OpenGL Renderer: {}", PlatformOpenGL._wglGetString(0x1F01));
		
		List<String> exts = PlatformOpenGL.dumpActiveExtensions();
		if(exts.isEmpty()) {
			logger.info("Unlocked the following OpenGL ES extensions: (NONE)");
		}else {
			Collections.sort(exts);
			logger.info("Unlocked the following OpenGL ES extensions:");
			for(int i = 0, l = exts.size(); i < l; ++i) {
				logger.info(" - {}", exts.get(i));
			}
		}
		
		mainFramebuffer = webgl.createFramebuffer();
		WebGLBackBuffer.initBackBuffer(webgl, mainFramebuffer, new OpenGLObjects.FramebufferGL(mainFramebuffer), sw, sh);
		PlatformInput.initWindowSize(sw, sh, (float)r);
		
		EarlyLoadScreen.paintScreen(glesVer, PlatformOpenGL.checkVAOCapable());
		
		if(PlatformAssets.assets == null || !PlatformAssets.assets.isEmpty()) {
			PlatformAssets.assets = new HashMap<>();
		}

		EPKDownloadHelper.downloadEPKFilesOfVersion(ClientMain.configEPKFiles,
				teavmCfg.isEnableEPKVersionCheckTeaVM() ? EaglercraftVersion.EPKVersionIdentifier : null,
				PlatformAssets.assets);

		logger.info("Loaded {} resources from EPKs", PlatformAssets.assets.size());

		byte[] finalLoadScreen = PlatformAssets.getResourceBytes("/assets/eagler/eagtek.png");

		if(finalLoadScreen != null) {
			EarlyLoadScreen.loadFinal(finalLoadScreen);
			EarlyLoadScreen.paintFinal(PlatformOpenGL.checkVAOCapable(), false);
		}else {
			PlatformOpenGL._wglClearColor(1.0f, 0.0f, 1.0f, 1.0f);
			PlatformOpenGL._wglClear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT);
			PlatformInput.update();
		}

		logger.info("Initializing filesystem...");

		IEaglerFilesystem resourcePackFilesystem = Filesystem.getHandleFor(getClientConfigAdapter().getWorldsDB());
		VFile2.setPrimaryFilesystem(resourcePackFilesystem);
		EaglerFolderResourcePack.setSupported(true);

		if(!EaglerFolderResourcePack.isSupported()) {
			logger.error("Resource packs will be disabled for this session");
		}

		logger.info("Initializing sound engine...");

		PlatformInput.pressAnyKeyScreen();

		PlatformAudio.initialize();

		if(finalLoadScreen != null) {
			EarlyLoadScreen.paintFinal(PlatformOpenGL.checkVAOCapable(), false);
		}else {
			PlatformOpenGL._wglClearColor(1.0f, 0.0f, 1.0f, 1.0f);
			PlatformOpenGL._wglClear(RealOpenGLEnums.GL_COLOR_BUFFER_BIT);
			PlatformInput.update();
		}

		logger.info("Platform initialization complete");
	}

	@JSBody(params = { "win" }, script = "win.alert(\"WARNING: Detected \\\"experimental\\\" WebGL 1.0 support, certain graphics API features may be missing, and therefore EaglercraftX may malfunction and crash!\");")
	private static native void experimentalWebGLAlert(Window win);

	private static void dumpShims(Set<EnumES6Shims> shims) {
		if(!shims.isEmpty()) {
			logger.info("(Enabled {} shims: {})", shims.size(), String.join(", ", Collections2.transform(shims, (shim) -> shim.shimDesc)));
		}
	}

	@JSBody(params = { }, script = "return {antialias: false, depth: false, powerPreference: \"high-performance\", desynchronized: false, preserveDrawingBuffer: false, premultipliedAlpha: false, alpha: false};")
	public static native JSObject youEagler();

	public static void destroy() {
		logger.fatal("Game tried to destroy the context! Browser runtime can't do that");
	}

	public static EnumPlatformType getPlatformType() {
		return EnumPlatformType.JAVASCRIPT;
	}

	public static EnumPlatformAgent getPlatformAgent() {
		return EnumPlatformAgent.getFromUA(getUserAgentString());
	}

	@JSBody(params = { }, script = "return navigator.userAgent||null;")
	public static native String getUserAgentString();

	public static EnumPlatformOS getPlatformOS() {
		return EnumPlatformOS.getFromUA(getUserAgentString());
	}

	@JSBody(params = { }, script = "return (typeof visualViewport !== \"undefined\");")
	private static native boolean isVisualViewportSupported();

	@JSBody(params = { }, script = "return visualViewport;")
	static native VisualViewport getVisualViewport();

	public static void requestANGLE(EnumPlatformANGLE plaf) {
	}

	public static EnumPlatformANGLE getPlatformANGLE() {
		return EnumPlatformANGLE.fromGLRendererString(getGLRenderer());
	}

	public static String getGLVersion() {
		String ret = PlatformOpenGL._wglGetString(RealOpenGLEnums.GL_VERSION);
		if(ret != null) {
			return ret;
		}else {
			return "null";
		}
	}

	public static String getGLRenderer() {
		String ret = PlatformOpenGL._wglGetString(RealOpenGLEnums.GL_RENDERER);
		if(ret != null) {
			return ret;
		}else {
			return "null";
		}
	}

	public static ByteBuffer allocateByteBuffer(int length) {
		return EaglerArrayBufferAllocator.allocateByteBuffer(length);
	}

	public static IntBuffer allocateIntBuffer(int length) {
		return EaglerArrayBufferAllocator.allocateIntBuffer(length);
	}

	public static FloatBuffer allocateFloatBuffer(int length) {
		return EaglerArrayBufferAllocator.allocateFloatBuffer(length);
	}

	public static ByteBuffer castPrimitiveByteArray(byte[] array) {
		return EaglerArrayBufferAllocator.wrapByteBufferTeaVM(TeaVMUtils.unwrapByteArray(array));
	}

	public static IntBuffer castPrimitiveIntArray(int[] array) {
		return EaglerArrayBufferAllocator.wrapIntBufferTeaVM(TeaVMUtils.unwrapIntArray(array));
	}

	public static FloatBuffer castPrimitiveFloatArray(float[] array) {
		return EaglerArrayBufferAllocator.wrapFloatBufferTeaVM(TeaVMUtils.unwrapFloatArray(array));
	}

	public static byte[] castNativeByteBuffer(ByteBuffer buffer) {
		return TeaVMUtils.wrapUnsignedByteArray(EaglerArrayBufferAllocator.getDataView8Unsigned(buffer));
	}

	public static int[] castNativeIntBuffer(IntBuffer buffer) {
		return TeaVMUtils.wrapIntArray(EaglerArrayBufferAllocator.getDataView32(buffer));
	}

	public static float[] castNativeFloatBuffer(FloatBuffer buffer) {
		return TeaVMUtils.wrapFloatArray(EaglerArrayBufferAllocator.getDataView32F(buffer));
	}

	public static void freeByteBuffer(ByteBuffer byteBuffer) {
		
	}
	
	public static void freeIntBuffer(IntBuffer intBuffer) {
		
	}
	
	public static void freeFloatBuffer(FloatBuffer floatBuffer) {
		
	}

	public static boolean hasFetchSupportTeaVM() {
		return hasFetchSupport;
	}

	public static void downloadRemoteURIByteArray(String assetPackageURI, final Consumer<byte[]> cb) {
		downloadRemoteURIByteArray(assetPackageURI, false, cb);
	}

	public static void downloadRemoteURIByteArray(String assetPackageURI, boolean useCache, final Consumer<byte[]> cb) {
		downloadRemoteURI(assetPackageURI, useCache, arr -> cb.accept(TeaVMUtils.wrapByteArrayBuffer(arr)));
	}

	public static void downloadRemoteURI(String assetPackageURI, final Consumer<ArrayBuffer> cb) {
		downloadRemoteURI(assetPackageURI, false, cb);
	}

	public static void downloadRemoteURI(String assetPackageURI, boolean useCache, final Consumer<ArrayBuffer> cb) {
		if(hasFetchSupport) {
			downloadRemoteURIFetch(assetPackageURI, useCache, new AsyncCallback<ArrayBuffer>() {
				@Override
				public void complete(ArrayBuffer result) {
					cb.accept(result);
				}
	
				@Override
				public void error(Throwable e) {
					EagRuntime.debugPrintStackTrace(e);
					cb.accept(null);
				}
			});
		}else {
			downloadRemoteURIXHR(assetPackageURI, new AsyncCallback<ArrayBuffer>() {
				@Override
				public void complete(ArrayBuffer result) {
					cb.accept(result);
				}
	
				@Override
				public void error(Throwable e) {
					EagRuntime.debugPrintStackTrace(e);
					cb.accept(null);
				}
			});
		}
	}

	@Async
	private static native ArrayBuffer downloadRemoteURIXHR(final String assetPackageURI);

	private static void downloadRemoteURIXHR(final String assetPackageURI, final AsyncCallback<ArrayBuffer> cb) {
		final boolean isDat = isDataURL(assetPackageURI);
		if(isDat && !hasDataURLSupport) {
			cb.complete(TeaVMUtils.unwrapArrayBuffer(TeaVMDataURLManager.decodeDataURLFallback(assetPackageURI)));
			return;
		}
		TeaVMFetchJS.doXHRDownload(assetPackageURI, isDat ? (data) -> {
					if(data != null) {
						cb.complete(data);
					}else {
						logger.error("Caught an error decoding data URL via XHR, doing it the slow way instead...");
						byte[] b = null;
						try {
							b = TeaVMDataURLManager.decodeDataURLFallback(assetPackageURI);
						}catch(Throwable t) {
							logger.error("Failed to manually decode data URL!", t);
							cb.complete(null);
							return;
						}
						cb.complete(b == null ? null : TeaVMUtils.unwrapArrayBuffer(b));
					}
				} : cb::complete);
	}

	@Async
	private static native ArrayBuffer downloadRemoteURIFetch(final String assetPackageURI, final boolean forceCache);

	private static void downloadRemoteURIFetch(final String assetPackageURI, final boolean useCache, final AsyncCallback<ArrayBuffer> cb) {
		final boolean isDat = isDataURL(assetPackageURI);
		if(isDat && !hasDataURLSupport) {
			cb.complete(TeaVMUtils.unwrapArrayBuffer(TeaVMDataURLManager.decodeDataURLFallback(assetPackageURI)));
			return;
		}
		TeaVMFetchJS.doFetchDownload(assetPackageURI, useCache ? "force-cache" : "no-store",
				isDat ? (data) -> {
					if(data != null) {
						cb.complete(data);
					}else {
						logger.error("Caught an error decoding data URL via fetch, doing it the slow way instead...");
						byte[] b = null;
						try {
							b = TeaVMDataURLManager.decodeDataURLFallback(assetPackageURI);
						}catch(Throwable t) {
							logger.error("Failed to manually decode data URL!", t);
							cb.complete(null);
							return;
						}
						cb.complete(b == null ? null : TeaVMUtils.unwrapArrayBuffer(b));
					}
				} : cb::complete);
	}

	public static ArrayBuffer downloadRemoteURI(String assetPackageURI) {
		if(hasFetchSupport) {
			return downloadRemoteURIFetch(assetPackageURI, true);
		}else {
			return downloadRemoteURIXHR(assetPackageURI);
		}
	}

	public static ArrayBuffer downloadRemoteURI(final String assetPackageURI, final boolean forceCache) {
		if(hasFetchSupport) {
			return downloadRemoteURIFetch(assetPackageURI, forceCache);
		}else {
			return downloadRemoteURIXHR(assetPackageURI);
		}
	}
	
	private static boolean isDataURL(String url) {
		return url.length() > 5 && url.substring(0, 5).equalsIgnoreCase("data:");
	}
	
	public static boolean isDebugRuntime() {
		return false;
	}
	
	public static void writeCrashReport(String crashDump) {
		ClientMain.showCrashScreen(crashDump);
	}

	@JSBody(params = { "evt", "mainWin" }, script = "return evt.source === mainWin;")
	private static native boolean sourceEquals(MessageEvent evt, Window mainWin);
	
	protected static void handleWindowMessage(MessageEvent evt) {
		if(sourceEquals(evt, win)) {
			boolean b = false;
			ImmediateContinue cont;
			synchronized(immediateContLock) {
				cont = currentLegacyContinueHack;
				if(cont != null) {
					try {
						b = cont.isValidToken(evt.getData());
					}catch(Throwable t) {
					}
					if(b) {
						currentLegacyContinueHack = null;
					}
				}
			}
			if(b) {
				cont.execute();
			}
		}else {
			PlatformWebView.onWindowMessageRecieved(evt);
		}
	}

	public static void swapDelayTeaVM() {
		if(!useDelayOnSwap && immediateContinueSupport) {
			immediateContinueTeaVM0();
		}else {
			sleep(0);
		}
	}

	public static void immediateContinue() {
		if(immediateContinueSupport) {
			immediateContinueTeaVM0();
		}else {
			sleep(0);
		}
	}

	public static boolean immediateContinueSupported() {
		return immediateContinueSupport;
	}

	@Async
	private static native void immediateContinueTeaVM0();

	private static void immediateContinueTeaVM0(final AsyncCallback<Void> cb) {
		synchronized(immediateContLock) {
			if(immediateContinueChannel != null) {
				if(currentMsgChannelContinueHack != null) {
					cb.error(new IllegalStateException("Main thread is already waiting for an immediate continue callback!"));
					return;
				}
				currentMsgChannelContinueHack = () -> {
					cb.complete(null);
				};
				try {
					immediateContinueChannel.getPort2().postMessage(emptyJSString);
				}catch(Throwable t) {
					currentMsgChannelContinueHack = null;
					logger.error("Caught error posting immediate continue, using setTimeout instead");
					Window.setTimeout(() -> cb.complete(null), 0);
				}
			}else {
				if(currentLegacyContinueHack != null) {
					cb.error(new IllegalStateException("Main thread is already waiting for an immediate continue callback!"));
					return;
				}
				final JSString token = JSString.valueOf(EaglercraftUUID.randomUUID().toString());
				currentLegacyContinueHack = new ImmediateContinue() {
	
					@Override
					public boolean isValidToken(JSObject someObject) {
						return token == someObject;
					}
	
					@Override
					public void execute() {
						cb.complete(null);
					}
	
				};
				try {
					win.postMessage(token, windowMessagePostOrigin);
				}catch(Throwable t) {
					currentLegacyContinueHack = null;
					logger.error("Caught error posting immediate continue, using setTimeout instead");
					Window.setTimeout(() -> cb.complete(null), 0);
				}
			}
		}
	}

	private static void checkImmediateContinueSupport() {
		immediateContinueSupport = false;
		windowMessagePostOrigin = getOriginForPost(win);

		int stat = checkImmediateContinueSupport0();
		if(stat == IMMEDIATE_CONT_SUPPORTED) {
			immediateContinueSupport = true;
			return;
		}else if(stat == IMMEDIATE_CONT_FAILED_NOT_ASYNC) {
			logger.error("MessageChannel fast immediate continue hack is incompatible with this browser due to actually continuing immediately!");
		}else if(stat == IMMEDIATE_CONT_FAILED_NOT_CONT) {
			logger.error("MessageChannel fast immediate continue hack is incompatible with this browser due to startup check failing!");
		}else if(stat == IMMEDIATE_CONT_FAILED_EXCEPTIONS) {
			logger.error("MessageChannel fast immediate continue hack is incompatible with this browser due to exceptions!");
		}
		logger.info("Note: Using legacy fast immediate continue based on window.postMessage instead");
		stat = checkLegacyImmediateContinueSupport0();
		if(stat == IMMEDIATE_CONT_SUPPORTED) {
			immediateContinueSupport = true;
			return;
		}else if(stat == IMMEDIATE_CONT_FAILED_NOT_ASYNC) {
			logger.error("Legacy fast immediate continue hack will be disable due actually continuing immediately!");
			return;
		}
		logger.warn("Legacy fast immediate continue hack failed for target \"{}\", attempting to use target \"*\" instead", windowMessagePostOrigin);
		windowMessagePostOrigin = "*";
		stat = checkLegacyImmediateContinueSupport0();
		if(stat == IMMEDIATE_CONT_SUPPORTED) {
			immediateContinueSupport = true;
		}else if(stat == IMMEDIATE_CONT_FAILED_NOT_ASYNC) {
			logger.error("Legacy fast immediate continue hack will be disable due actually continuing immediately!");
		}else if(stat == IMMEDIATE_CONT_FAILED_NOT_CONT) {
			logger.error("Legacy fast immediate continue hack will be disable due to startup check failing!");
		}else if(stat == IMMEDIATE_CONT_FAILED_EXCEPTIONS) {
			logger.error("Legacy fast immediate continue hack will be disable due to exceptions!");
		}
	}

	private static final JSString emptyJSString = JSString.valueOf("");

	private static final int IMMEDIATE_CONT_SUPPORTED = 0;
	private static final int IMMEDIATE_CONT_FAILED_NOT_ASYNC = 1;
	private static final int IMMEDIATE_CONT_FAILED_NOT_CONT = 2;
	private static final int IMMEDIATE_CONT_FAILED_EXCEPTIONS = 3;

	private static int checkImmediateContinueSupport0() {
		try {
			if(!MessageChannel.supported()) {
				return IMMEDIATE_CONT_SUPPORTED;
			}
			immediateContinueChannel = MessageChannel.create();
			immediateContinueChannel.getPort1().addEventListener("message", new EventListener<MessageEvent>() {
				@Override
				public void handleEvent(MessageEvent evt) {
					Runnable toRun;
					synchronized(immediateContLock) {
						toRun = currentMsgChannelContinueHack;
						currentMsgChannelContinueHack = null;
					}
					if(toRun != null) {
						toRun.run();
					}
				}
			});
			immediateContinueChannel.getPort1().start();
			immediateContinueChannel.getPort2().start();
			final boolean[] checkMe = new boolean[1];
			checkMe[0] = false;
			currentMsgChannelContinueHack = () -> {
				checkMe[0] = true;
			};
			immediateContinueChannel.getPort2().postMessage(emptyJSString);
			if(checkMe[0]) {
				currentMsgChannelContinueHack = null;
				if(immediateContinueChannel != null) {
					safeShutdownChannel(immediateContinueChannel);
				}
				immediateContinueChannel = null;
				return IMMEDIATE_CONT_FAILED_NOT_ASYNC;
			}
			sleep(10);
			currentMsgChannelContinueHack = null;
			if(!checkMe[0]) {
				if(immediateContinueChannel != null) {
					safeShutdownChannel(immediateContinueChannel);
				}
				immediateContinueChannel = null;
				return IMMEDIATE_CONT_FAILED_NOT_CONT;
			}else {
				return IMMEDIATE_CONT_SUPPORTED;
			}
		}catch(Throwable t) {
			currentMsgChannelContinueHack = null;
			if(immediateContinueChannel != null) {
				safeShutdownChannel(immediateContinueChannel);
			}
			immediateContinueChannel = null;
			return IMMEDIATE_CONT_FAILED_EXCEPTIONS;
		}
	}

	private static void safeShutdownChannel(MessageChannel chan) {
		try {
			chan.getPort1().close();
		}catch(Throwable tt) {
		}
		try {
			chan.getPort2().close();
		}catch(Throwable tt) {
		}
	}

	private static int checkLegacyImmediateContinueSupport0() {
		try {
			final JSString token = JSString.valueOf(EaglercraftUUID.randomUUID().toString());
			final boolean[] checkMe = new boolean[1];
			checkMe[0] = false;
			currentLegacyContinueHack = new ImmediateContinue() {

				@Override
				public boolean isValidToken(JSObject someObject) {
					return token == someObject;
				}

				@Override
				public void execute() {
					checkMe[0] = true;
				}

			};
			win.postMessage(token, windowMessagePostOrigin);
			if(checkMe[0]) {
				currentLegacyContinueHack = null;
				return IMMEDIATE_CONT_FAILED_NOT_ASYNC;
			}
			sleep(10);
			currentLegacyContinueHack = null;
			if(!checkMe[0]) {
				return IMMEDIATE_CONT_FAILED_NOT_CONT;
			}else {
				return IMMEDIATE_CONT_SUPPORTED;
			}
		}catch(Throwable t) {
			currentLegacyContinueHack = null;
			return IMMEDIATE_CONT_FAILED_EXCEPTIONS;
		}
	}

	@JSBody(params = { "win" }, script = "if((typeof location.origin === \"string\") && location.origin.length > 0) {"
			+ "var orig = location.origin; if(orig.indexOf(\"file:\") === 0) orig = \"null\"; return orig; }"
			+ "else return \"*\";")
	private static native String getOriginForPost(Window win);

	public static void removeEventHandlers() {
		try {
			immediateContinueSupport = false;
			if(windowMessageListener != null) {
				win.removeEventListener("message", windowMessageListener);
				windowMessageListener = null;
			}
		}catch(Throwable t) {
		}
		try {
			PlatformInput.removeEventHandlers();
		}catch(Throwable t) {
		}
	}
	
	public static void getStackTrace(Throwable t, Consumer<String> ret) {
		JSObject o = JSExceptions.getJSException(t);
		if(o != null && TeaVMUtils.isTruthy(o)) {
			try {
				String stack = TeaVMUtils.getStackSafe(o);
				if(stack != null) {
					String[] stackElements = stack.split("[\\r\\n]+");
					if(stackElements.length > 0) {
						if(isDeobfStackTraces) {
							TeaVMRuntimeDeobfuscator.initialize();
							TeaVMRuntimeDeobfuscator.deobfExceptionStack(Arrays.asList(stackElements));
						}
						for(int i = 0; i < stackElements.length; ++i) {
							String str = stackElements[i].trim();
							if(str.startsWith("at ")) {
								str = str.substring(3).trim();
							}
							ret.accept(str);
						}
						return;
					}
				}
			}catch(Throwable tt) {
				ret.accept("[ error: " + tt.toString() + " ]");
			}
		}
		getFallbackStackTrace(t, ret);
	}
	
	private static void getFallbackStackTrace(Throwable t, Consumer<String> ret) {
		StackTraceElement[] el = t.getStackTrace();
		if(el.length > 0) {
			for(int i = 0; i < el.length; ++i) {
				ret.accept(el[i].toString());
			}
		}else {
			ret.accept("[no stack trace]");
		}
	}
	
	@JSBody(params = { "o" }, script = "console.error(o);")
	public static native void printNativeExceptionToConsoleTeaVM(JSObject o);
	
	public static boolean printJSExceptionIfBrowser(Throwable t) {
		if(t != null) {
			JSObject o = JSExceptions.getJSException(t);
			if(o != null && TeaVMUtils.isTruthy(o)) {
				printNativeExceptionToConsoleTeaVM(o);
				return true;
			}
		}
		return false;
	}

	public static void exit() {
		logger.fatal("Game is attempting to exit!");
	}

	public static void setThreadName(String string) {
		currentThreadName = string;
	}

	// Borealis: real numbers where the browser reports them (Chrome / ChromeOS)
	@JSBody(params = { "i" }, script = "var m = (typeof performance === \"object\") ? performance.memory : null;"
			+ "if (!m) return -1; return i === 0 ? m.jsHeapSizeLimit : (i === 1 ? m.totalJSHeapSize : m.usedJSHeapSize);")
	private static native double getJSMemory(int i);

	public static long maxMemory() {
		double d = getJSMemory(0);
		return d > 0 ? (long) d : 1073741824l;
	}

	public static long totalMemory() {
		double d = getJSMemory(1);
		return d > 0 ? (long) d : 1073741824l;
	}

	public static long freeMemory() {
		double t = getJSMemory(1), u = getJSMemory(2);
		return t > 0 && u >= 0 ? (long) Math.max(0, t - u) : 1073741824l;
	}
	
	public static String getCallingClass(int backTrace) {
		return null;
	}
	
	public static OutputStream newDeflaterOutputStream(OutputStream os) throws IOException {
		return new DeflaterOutputStream(os);
	}
	
	@SuppressWarnings("deprecation")
	public static int deflateFull(byte[] input, int inputOff, int inputLen, byte[] output, int outputOff,
			int outputLen) throws IOException {
		Deflater df = new Deflater();
		df.setInput(input, inputOff, inputLen, false);
		df.setOutput(output, outputOff, outputLen);
		df.init(5);
		int c;
		do {
			c = df.deflate(4);
			if(c != 0 && c != 1) {
				throw new IOException("Deflater failed! Code " + c);
			}
		}while(c != 1);
		return (int)df.getTotalOut();
	}
	
	public static OutputStream newGZIPOutputStream(OutputStream os) throws IOException {
		return new GZIPOutputStream(os);
	}
	
	public static InputStream newInflaterInputStream(InputStream is) throws IOException {
		return new InflaterInputStream(is);
	}
	
	@SuppressWarnings("deprecation")
	public static int inflateFull(byte[] input, int inputOff, int inputLen, byte[] output, int outputOff,
			int outputLen) throws IOException {
		Inflater df = new Inflater();
		df.setInput(input, inputOff, inputLen, false);
		df.setOutput(output, outputOff, outputLen);
		int c;
		do {
			c = df.inflate(0);
			if(c != 0 && c != 1) {
				throw new IOException("Inflater failed! Code " + c);
			}
		}while(c != 1);
		return (int)df.getTotalOut();
	}
	
	public static InputStream newGZIPInputStream(InputStream is) throws IOException {
		return new GZIPInputStream(is);
	}
	
	@JSBody(params = { }, script = "return location.protocol && location.protocol.toLowerCase() === \"https:\";")
	public static native boolean requireSSL();
	
	@JSBody(params = { }, script = "return location.protocol && location.protocol.toLowerCase() === \"file:\";")
	public static native boolean isOfflineDownloadURL();
	
	public static IClientConfigAdapter getClientConfigAdapter() {
		return TeaVMClientConfigAdapter.instance;
	}

	public static long randomSeed() {
		return (long)(Math.random() * 9007199254740991.0);
	}

	private static String currentThreadName = "main";

	public static String currentThreadName() {
		return currentThreadName;
	}

	@JSBody(params = { "steadyTimeFunc" }, script = "return steadyTimeFunc();")
	private static native double steadyTimeMillis0(JSObject steadyTimeFunc);

	public static double steadyTimeMillisTeaVM() {
		return steadyTimeMillis0(steadyTimeFunc);
	}

	public static long steadyTimeMillis() {
		return (long)steadyTimeMillis0(steadyTimeFunc);
	}

	public static long nanoTime() {
		return (long)(steadyTimeMillis0(steadyTimeFunc) * 1000000.0);
	}

	@Async
	public static native void sleep(int millis);

	@org.teavm.jso.JSFunctor
	private interface BcWake extends JSObject {
		void wake();
	}

	/**
	 * Borealis: a sleep for when the tab is in the background. Chrome slows normal
	 * timers in hidden tabs to once a second (and after 5 minutes to once a minute), which
	 * would stall the game and anything automated; timers in a Web Worker keep their pace.
	 */
	@org.teavm.jso.JSBody(params = { "ms", "cb" }, script = "var w = window.__bcTimer;"
			+ "if (w === undefined) { try { var src = 'onmessage=function(e){setTimeout(function(){postMessage(0);},e.data);};';"
			+ " w = new Worker(URL.createObjectURL(new Blob([src], {type: 'text/javascript'}))); w.__q = [];"
			+ " w.onmessage = function() { var f = w.__q.shift(); if (f) f(); }; } catch (e) { w = null; } window.__bcTimer = w; }"
			+ "if (!w) { setTimeout(cb, ms); return; } w.__q.push(cb); w.postMessage(ms);")
	private static native void bcWorkerSleep0(int ms, BcWake cb);

	@Async
	public static native void sleepBackground(int millis);

	private static void sleepBackground(int millis, final AsyncCallback<Void> callback) {
		bcWorkerSleep0(millis, new BcWake() {
			public void wake() {
				callback.complete(null);
			}
		});
	}

	private static void sleep(int millis, final AsyncCallback<Void> callback) {
		Platform.schedule(new DumbSleepHandler(callback), millis);
	}

	private static class DumbSleepHandler implements PlatformRunnable {
		private final AsyncCallback<Void> callback;
		private DumbSleepHandler(AsyncCallback<Void> callback) {
			this.callback = callback;
		}
		@Override
		public void run() {
			callback.complete(null);
		}
	}

	// ---- Borealis: Friends (an ntfy relay: Server-Sent Events in, HTTP POST/PUT out).
	// Everything arrives in one queue as small JSON strings that the Java side polls.
	// Local names in these scripts all start with "bc" so they never clash with TeaVM's
	// renamed parameters.

	private static final String BC_INIT = "var bcK = window.__bcChat || (window.__bcChat = { q: [], es: {}, st: {}, f: {} });"
			// a copy of every picture / clip / config sent or received, so nothing expires (IndexedDB 'borealis-media')
			+ "if (!bcK.mOpen) { bcK.mOpen = function(bcCb) { if (bcK.mDb) { bcCb(bcK.mDb); return; } if (bcK.mFail) { bcCb(null); return; }"
			+ "  try { var bcR = indexedDB.open('borealis-media', 1); bcR.onupgradeneeded = function() { bcR.result.createObjectStore('m'); };"
			+ "   bcR.onsuccess = function() { bcK.mDb = bcR.result; bcCb(bcK.mDb); }; bcR.onerror = function() { bcK.mFail = true; bcCb(null); }; }"
			+ "  catch (bcE) { bcK.mFail = true; bcCb(null); } };"
			+ " bcK.mPut = function(bcU, bcB) { if (!bcU || !bcB) return; bcK.mOpen(function(bcDb) { if (!bcDb) return;"
			+ "  try { bcDb.transaction('m', 'readwrite').objectStore('m').put(bcB, bcU); } catch (bcE) {} }); };"
			+ " bcK.mGet = function(bcU, bcCb) { bcK.mOpen(function(bcDb) { if (!bcDb) { bcCb(null); return; }"
			+ "  try { var bcQ = bcDb.transaction('m', 'readonly').objectStore('m').get(bcU); bcQ.onsuccess = function() { bcCb(bcQ.result || null); };"
			+ "   bcQ.onerror = function() { bcCb(null); }; } catch (bcE) { bcCb(null); } }); };"
			+ " bcK.mFetch = function(bcU) { return new Promise(function(bcOk, bcNo) { bcK.mGet(bcU, function(bcB) { if (bcB) { bcOk(bcB); return; }"
			+ "  fetch(bcU).then(function(bcR) { if (!bcR.ok) throw 1; return bcR.blob(); }).then(function(bcB2) { bcK.mPut(bcU, bcB2); bcOk(bcB2); })"
			+ "  .catch(function() { bcNo(1); }); }); }); }; }";

	@JSBody(params = { "key", "url" }, script = BC_INIT
			+ "if (bcK.es[key]) { try { bcK.es[key].close(); } catch (bcE) {} } bcK.st[key] = 0;"
			+ "try { var bcS = new EventSource(url); bcK.es[key] = bcS;"
			+ " bcS.onopen = function() { if (bcK.es[key] === bcS) bcK.st[key] = 1; };"
			+ " bcS.onerror = function() { if (bcK.es[key] === bcS) bcK.st[key] = 2; };"
			+ " bcS.onmessage = function(bcM) { if (bcK.es[key] !== bcS) return; try { var bcD = JSON.parse(bcM.data);"
			+ "  if (bcD.event !== 'message') return;"
			+ "  bcK.q.push(JSON.stringify({ k: key, id: bcD.id, time: bcD.time, topic: bcD.topic, m: bcD.message || '',"
			+ "   a: bcD.attachment ? bcD.attachment.url : null }));"
			+ "  if (bcK.q.length > 400) bcK.q.shift(); } catch (bcX) {} };"
			+ "} catch (bcE) { bcK.st[key] = 2; }")
	public static native void bcNetOpen(String key, String url);

	@JSBody(params = { "key" }, script = BC_INIT
			+ "if (bcK.es[key]) { try { bcK.es[key].close(); } catch (bcE) {} } delete bcK.es[key]; bcK.st[key] = 0;")
	public static native void bcNetClose(String key);

	/** 0 = connecting / closed, 1 = connected, 2 = problem (EventSource keeps retrying). */
	@JSBody(params = { "key" }, script = BC_INIT + "return bcK.st[key] || 0;")
	public static native int bcNetState(String key);

	@JSBody(params = {}, script = BC_INIT + "return bcK.q.length ? bcK.q.shift() : null;")
	public static native String bcNetPoll();

	@JSBody(params = { "url", "body" }, script = BC_INIT
			+ "try { fetch(url, { method: 'POST', body: body }).then(function(bcR) {"
			+ " if (!bcR.ok) bcK.q.push(JSON.stringify({ k: 'err', s: bcR.status })); })"
			+ ".catch(function() { bcK.q.push(JSON.stringify({ k: 'err', s: 0 })); });"
			+ "} catch (bcE) { bcK.q.push(JSON.stringify({ k: 'err', s: 0 })); }")
	public static native void bcNetPost(String url, String body);

	@JSBody(params = { "url", "msg", "tag", "data" }, script = BC_INIT
			+ "var bcBlob = new Blob([data]);"
			+ "var bcP = window.createImageBitmap ? createImageBitmap(bcBlob) : Promise.reject(0);"
			+ "bcP.then(function(bcImg) {"
			+ " var bcSc = Math.min(1, 800 / Math.max(bcImg.width, bcImg.height));"
			+ " var bcC = document.createElement('canvas');"
			+ " bcC.width = Math.max(1, Math.round(bcImg.width * bcSc)); bcC.height = Math.max(1, Math.round(bcImg.height * bcSc));"
			+ " var bcG = bcC.getContext('2d'); bcG.fillStyle = '#ffffff'; bcG.fillRect(0, 0, bcC.width, bcC.height);"
			+ " bcG.drawImage(bcImg, 0, 0, bcC.width, bcC.height);"
			+ " return new Promise(function(bcOk) { bcC.toBlob(bcOk, 'image/jpeg', 0.85); });"
			+ "}).catch(function() { return bcBlob; }).then(function(bcOut) {"
			+ " bcK.upB = bcOut; return fetch(url + '?filename=image.jpg&message=' + encodeURIComponent(msg), { method: 'PUT', body: bcOut });"
			+ "}).then(function(bcR) { if (!bcR.ok) throw bcR.status; return bcR.json(); }).then(function(bcJ) {"
			+ " var bcA = bcJ.attachment ? bcJ.attachment.url : null; if (bcA) bcK.mPut(bcA, bcK.upB);"
			+ " bcK.q.push(JSON.stringify({ k: 'up', tag: tag, a: bcA }));"
			+ "}).catch(function(bcErr) { bcK.q.push(JSON.stringify({ k: 'up', tag: tag, err: String(bcErr) })); });")
	private static native void bcNetUpload0(String url, String msg, String tag, org.teavm.jso.typedarrays.Uint8Array data);

	@JSBody(params = { "url", "msg", "tag", "data", "name" }, script = BC_INIT
			+ "var bcFb = new Blob([data]);"
			+ "fetch(url + '?filename=' + encodeURIComponent(name) + '&message=' + encodeURIComponent(msg), { method: 'PUT', body: bcFb })"
			+ ".then(function(bcR) { if (!bcR.ok) throw bcR.status; return bcR.json(); }).then(function(bcJ) {"
			+ " var bcA = bcJ.attachment ? bcJ.attachment.url : null; if (bcA) bcK.mPut(bcA, bcFb);"
			+ " bcK.q.push(JSON.stringify({ k: 'up', tag: tag, a: bcA }));"
			+ "}).catch(function(bcErr) { bcK.q.push(JSON.stringify({ k: 'up', tag: tag, err: String(bcErr) })); });")
	private static native void bcNetUploadFile0(String url, String msg, String tag, org.teavm.jso.typedarrays.Uint8Array data, String name);

	/** Posts a file as it is (no picture shrinking) as an attachment; the result comes back as a "up" event. */
	public static void bcNetUploadFile(String url, String msg, String tag, byte[] data, String name) {
		bcNetUploadFile0(url, msg, tag, net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.unwrapUnsignedByteArray(data), name);
	}

	/** Shrinks a picture to at most 800px (JPEG) and posts it as an attachment; the result comes back as a "up" event. */
	public static void bcNetUpload(String url, String msg, String tag, byte[] data) {
		bcNetUpload0(url, msg, tag, net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.unwrapUnsignedByteArray(data));
	}

	@JSBody(params = { "url" }, script = BC_INIT + "if (bcK.f[url]) return; bcK.f[url] = { s: 0 };"
			+ "bcK.mFetch(url).then(function(bcB) { return bcB.arrayBuffer(); })"
			+ ".then(function(bcB) { bcK.f[url] = { s: 1, d: new Uint8Array(bcB) }; })"
			+ ".catch(function() { bcK.f[url] = { s: -1 }; });")
	public static native void bcNetFetch(String url);

	/** Saves a copy of something a friend sent (a picture or config) while the relay still has it. */
	@JSBody(params = { "url" }, script = BC_INIT + "bcK.mFetch(url).catch(function() { bcK.q.push(JSON.stringify({ k: 'gone', u: url })); });")
	public static native void bcMediaKeep(String url);

	/**
	 * Uploads our saved copy of {@code oldUrl} again (a friend asked: theirs expired before they
	 * saw it). The new link comes back as an "up" event with this tag (no link: we don't have it).
	 */
	@JSBody(params = { "oldUrl", "topicUrl", "tag" }, script = BC_INIT
			+ "bcK.mGet(oldUrl, function(bcB) { if (!bcB) { bcK.q.push(JSON.stringify({ k: 'up', tag: tag, err: 'none' })); return; }"
			+ " var bcN = /\\.mp4$/.test(oldUrl) || /mp4/.test(bcB.type || '') ? 'clip.mp4' : /\\.webm$/.test(oldUrl) || (bcB.type && bcB.type.indexOf('video') === 0) ? 'clip.webm' : /\\.txt$/.test(oldUrl) ? 'config.txt' : 'image.jpg';"
			+ " fetch(topicUrl + '?filename=' + bcN + '&message=' + encodeURIComponent('{\"t\":\"re\"}'), { method: 'PUT', body: bcB })"
			+ " .then(function(bcR) { if (!bcR.ok) throw bcR.status; return bcR.json(); }).then(function(bcJ) {"
			+ "  var bcA = bcJ.attachment ? bcJ.attachment.url : null; if (bcA) bcK.mPut(bcA, bcB);"
			+ "  bcK.q.push(JSON.stringify({ k: 'up', tag: tag, a: bcA })); })"
			+ " .catch(function(bcErr) { bcK.q.push(JSON.stringify({ k: 'up', tag: tag, err: String(bcErr) })); }); });")
	public static native void bcMediaReupload(String oldUrl, String topicUrl, String tag);

	/** -1 failed, 0 downloading, 1 ready, 2 never asked. */
	@JSBody(params = { "url" }, script = BC_INIT + "var bcF = bcK.f[url]; return bcF ? bcF.s : 2;")
	public static native int bcNetFetchState(String url);

	@JSBody(params = { "url" }, script = BC_INIT + "var bcF = bcK.f[url]; if (!bcF || bcF.s !== 1) return null; delete bcK.f[url]; return bcF.d;")
	private static native org.teavm.jso.typedarrays.Uint8Array bcNetTake0(String url);

	public static byte[] bcNetTake(String url) {
		org.teavm.jso.typedarrays.Uint8Array a = bcNetTake0(url);
		return a == null ? null : net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.wrapUnsignedByteArray(a);
	}

	/**
	 * While the tab is in the background (or another window has focus): puts the number of
	 * new things in the tab title, "(2) Borealis", and shows a desktop notification if the
	 * player allowed them. Does nothing while the game is in front.
	 */
	@JSBody(params = { "title", "body" }, script = BC_INIT
			+ "if (!document.hidden && document.hasFocus()) return;"
			+ "if (!bcK.origTitle) { bcK.origTitle = document.title;"
			+ " var bcBack = function() { if (!document.hidden && document.hasFocus()) { bcK.unseen = 0; document.title = bcK.origTitle; } };"
			+ " document.addEventListener('visibilitychange', bcBack); window.addEventListener('focus', bcBack); }"
			+ "bcK.unseen = (bcK.unseen || 0) + 1; document.title = '(' + bcK.unseen + ') ' + bcK.origTitle;"
			+ "try { if (window.Notification && Notification.permission === 'granted') {"
			+ " var bcN = new Notification(title, { body: body, tag: 'borealis-friends', renotify: true });"
			+ " bcN.onclick = function() { try { window.focus(); bcN.close(); } catch (bcE) {} }; } } catch (bcE) {}")
	public static native void bcNotify(String title, String body);

	@JSBody(params = {}, script = "try { if (window.Notification && Notification.permission === 'default') {"
			+ " var bcP = Notification.requestPermission(); if (bcP && bcP.then) bcP.then(function() {}, function() {}); } } catch (bcE) {}")
	public static native void bcNotifyAsk();

	@JSBody(params = {}, script = "try { return window.Notification ? Notification.permission : 'unsupported'; } catch (bcE) { return 'unsupported'; }")
	public static native String bcNotifyState();

	/**
	 * Copies text: the old textarea + execCommand way (works on file:// pages and right
	 * after a click), and the Clipboard API as well where it's available.
	 */
	@JSBody(params = { "text" }, script = "var bcOk = false; var bcWas = document.activeElement;"
			+ "try { var bcT = document.createElement('textarea'); bcT.value = text; bcT.setAttribute('readonly', '');"
			+ " bcT.style.position = 'fixed'; bcT.style.left = '-9999px'; bcT.style.opacity = '0';"
			+ " document.body.appendChild(bcT); bcT.select(); bcOk = document.execCommand('copy'); document.body.removeChild(bcT);"
			+ "} catch (bcE) {}"
			+ "try { if (bcWas && bcWas.focus) bcWas.focus(); } catch (bcE) {}"
			+ "try { if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(text).then(function() {}, function() {}); bcOk = true; } } catch (bcE) {}"
			+ "return bcOk;")
	public static native boolean bcCopy(String text);

	/** A message the browser sends by itself when the tab is closed (sendBeacon). */
	@JSBody(params = { "url", "body" }, script = BC_INIT + "bcK.bye = { u: url, b: body };"
			+ "if (!bcK.byeSet) { bcK.byeSet = true; window.addEventListener('pagehide', function() {"
			+ " var bcY = window.__bcChat.bye; if (bcY && bcY.u && navigator.sendBeacon) { try { navigator.sendBeacon(bcY.u, bcY.b); } catch (bcE) {} } }); }")
	public static native void bcNetGoodbye(String url, String body);

	@JSBody(params = {}, script = "delete __isEaglerX188Running;")
	private static native void clearRunningFlag();

	public static void postCreate() {
		EarlyLoadScreen.paintFinal(true, true);
		EarlyLoadScreen.destroy();
	}

	static void beforeUnload() {
		if(SingleplayerServerController.isWorldRunning()) {
			SingleplayerServerController.autoSave();
		}
	}


	// ---- Borealis clips: recording the game (with its sound), a clip library (IndexedDB),
	// uploading clips for Friends, and a video player over the game ---------------------------

	private static final String BV_INIT = "var bcV = window.__bcClips || (window.__bcClips = { list: null, loading: false, d: {}, ver: 1, done: [], rec: null });"
			+ "if (!bcV.open) bcV.open = function(bcCb) { if (bcV.db) { bcCb(bcV.db); return; } if (bcV.failed) { bcCb(null); return; }"
			+ " try { var bcR = indexedDB.open('borealis-clips', 1);"
			+ "  bcR.onupgradeneeded = function() { bcR.result.createObjectStore('clips', { keyPath: 'id' }); };"
			+ "  bcR.onsuccess = function() { bcV.db = bcR.result; bcCb(bcV.db); };"
			+ "  bcR.onerror = function() { bcV.failed = true; bcCb(null); }; } catch (bcE) { bcV.failed = true; bcCb(null); } };"
			+ "if (!bcV.get) bcV.get = function(bcId, bcCb) { bcV.open(function(bcDb) { if (!bcDb) { bcCb(null); return; }"
			+ " var bcQ = bcDb.transaction('clips', 'readonly').objectStore('clips').get(bcId);"
			+ " bcQ.onsuccess = function() { bcCb(bcQ.result || null); }; bcQ.onerror = function() { bcCb(null); }; }); };";

	// recorder helpers (shared by clips, Record Screen and Instant replay)
	private static final String BV_REC = "if (!bcV.mk) { "
			// best recording format: 0 = MP4 when the browser can (plays everywhere), 1 = WebM first;
			// bcCo picks a codec first (1 H.264, 2 VP9, 3 VP8, 4 AV1), falling back to the usual list
			+ "bcV.mt = function(bcF, bcCo) { "
			+ " var bcMp4 = ['video/mp4;codecs=avc1.640028,mp4a.40.2', 'video/mp4;codecs=avc1.4d0028,mp4a.40.2', 'video/mp4;codecs=avc1,mp4a.40.2', 'video/mp4;codecs=avc1,opus', 'video/mp4']; "
			+ " var bcWm = ['video/webm;codecs=vp9,opus', 'video/webm;codecs=vp8,opus', 'video/webm']; "
			+ " var bcBy = [[], ['video/mp4;codecs=avc1.640028,mp4a.40.2', 'video/mp4;codecs=avc1,mp4a.40.2', 'video/mp4;codecs=avc1,opus', 'video/webm;codecs=h264,opus', 'video/webm;codecs=avc1,opus'], "
			+ "  ['video/webm;codecs=vp9,opus', 'video/mp4;codecs=vp09.00.10.08,opus', 'video/mp4;codecs=vp9,opus'], ['video/webm;codecs=vp8,opus'], "
			+ "  ['video/webm;codecs=av01,opus', 'video/webm;codecs=av1,opus', 'video/mp4;codecs=av01.0.08M.08,opus', 'video/mp4;codecs=av01.0.08M.08,mp4a.40.2']][bcCo || 0] || []; "
			+ " var bcRe = bcF === 1 ? /webm/ : /mp4/; "
			+ " var bcL = bcBy.filter(function(bcT) { return bcRe.test(bcT); }).concat(bcBy.filter(function(bcT) { return !bcRe.test(bcT); })) "
			+ "  .concat(bcF === 1 ? bcWm.concat(bcMp4) : bcMp4.concat(bcWm)); "
			+ " for (var bcI = 0; bcI < bcL.length; bcI++) { try { if (MediaRecorder.isTypeSupported(bcL[bcI])) return bcL[bcI]; } catch (bcE) {} } "
			+ " return ''; "
			+ "}; "
			+ "bcV.ext = function(bcT) { return /mp4/.test(bcT || '') ? '.mp4' : '.webm'; }; "
			// a stream of the game (its own canvas track, a copy of the game's sound) and the recorder
			// settings. bcO: fps, lv (0-3, 4 custom with mbps), res (0 full, 1 1080p, 2 720p, 3 480p),
			// fmt, codec, akbps, mic, micVol
			+ "bcV.src = function(bcC, bcA, bcO) { "
			+ " var bcFps = bcO.fps || 60, bcS = bcC.captureStream(bcFps), bcStop = [], bcW = bcC.width, bcH = bcC.height; "
			+ " try { bcS.getVideoTracks().forEach(function(bcT) { bcT.contentHint = 'motion'; }); } catch (bcE) {} "
			// a smaller size: the game is drawn into a scaled canvas every frame, and that is recorded
			+ " var bcTh = [0, 1080, 720, 480][bcO.res || 0] || 0; "
			+ " if (bcTh && bcH > bcTh) { "
			+ "  bcW = Math.max(2, Math.round(bcW * bcTh / bcH / 2) * 2); bcH = bcTh; "
			+ "  var bcCv = document.createElement('canvas'); bcCv.width = bcW; bcCv.height = bcH; var bcG = bcCv.getContext('2d'); bcG.imageSmoothingQuality = 'high'; "
			+ "  var bcVid = document.createElement('video'), bcIn = bcS, bcOn = true; bcVid.muted = true; bcVid.playsInline = true; bcVid.srcObject = bcIn; bcVid.play().catch(function() {}); "
			+ "  var bcDraw = function() { if (!bcOn) return; try { if (bcVid.readyState >= 2) bcG.drawImage(bcVid, 0, 0, bcW, bcH); } catch (bcE) {} "
			+ "   if (bcVid.requestVideoFrameCallback) bcVid.requestVideoFrameCallback(bcDraw); else requestAnimationFrame(bcDraw); }; "
			+ "  bcDraw(); bcS = bcCv.captureStream(bcFps); "
			+ "  bcStop.push(function() { bcOn = false; try { bcVid.pause(); bcVid.srcObject = null; } catch (bcE) {} bcIn.getTracks().forEach(function(bcT) { bcT.stop(); }); }); "
			+ " } "
			// the microphone, mixed with the game's sound (it joins a moment later, once the browser allows it)
			+ " var bcAud = bcA; "
			+ " if (bcO.mic && navigator.mediaDevices && navigator.mediaDevices.getUserMedia) { try { "
			+ "  var bcCtx = new (window.AudioContext || window.webkitAudioContext)(), bcDst = bcCtx.createMediaStreamDestination(), bcMic = null; "
			+ "  if (bcA && bcA.getAudioTracks().length) bcCtx.createMediaStreamSource(bcA).connect(bcDst); "
			+ "  var bcMg = bcCtx.createGain(); bcMg.gain.value = bcO.micVol == null ? 1 : bcO.micVol; bcMg.connect(bcDst); "
			+ "  navigator.mediaDevices.getUserMedia({ audio: { echoCancellation: true, noiseSuppression: true } }).then(function(bcM) { bcMic = bcM; "
			+ "   if (bcCtx.state === 'closed') { bcM.getTracks().forEach(function(bcT) { bcT.stop(); }); return; } bcCtx.createMediaStreamSource(bcM).connect(bcMg); }, "
			+ "   function() { bcV.done.push(JSON.stringify({ kind: 'mic', err: 1 })); }); "
			+ "  bcStop.push(function() { try { bcCtx.close(); } catch (bcE) {} if (bcMic) bcMic.getTracks().forEach(function(bcT) { bcT.stop(); }); }); "
			+ "  bcAud = bcDst.stream; } catch (bcE) { bcAud = bcA; } } "
			+ " else if (bcO.mic) bcV.done.push(JSON.stringify({ kind: 'mic', err: 2 })); "
			+ " if (bcAud) { try { bcAud.getAudioTracks().forEach(function(bcT) { bcS.addTrack(bcT.clone()); }); } catch (bcE) {} } "
			+ " var bcLv = bcO.lv || 0, bcBps; "
			+ " if (bcLv >= 4) bcBps = Math.round(Math.max(0.5, Math.min(80, bcO.mbps || 10)) * 1000000); "
			+ " else bcBps = Math.round(Math.max(1500000, Math.min(50000000, bcW * bcH * bcFps * [0.045, 0.09, 0.15, 0.24][Math.max(0, bcLv)]))); "
			+ " var bcMt = bcV.mt(bcO.fmt || 0, bcO.codec || 0), bcOo = { videoBitsPerSecond: bcBps, audioBitsPerSecond: (bcO.akbps || 192) * 1000 }; "
			+ " if (bcMt) bcOo.mimeType = bcMt; "
			+ " return { s: bcS, o: bcOo, t: /mp4/.test(bcMt) ? 'video/mp4' : 'video/webm', w: bcW, h: bcH, stop: bcStop }; "
			+ "}; "
			+ "bcV.end = function(bcSrc) { try { bcSrc.s.getTracks().forEach(function(bcT) { bcT.stop(); }); } catch (bcE) {} "
			+ " (bcSrc.stop || []).forEach(function(bcF) { try { bcF(); } catch (bcE) {} }); }; "
			// one recorder on a stream: fin(cb) stops it and hands over the video, drop() throws it away
			+ "bcV.mk = function(bcSrc) { "
			+ " var bcR = new MediaRecorder(bcSrc.s, bcSrc.o), bcX = { r: bcR, ch: [], t0: Date.now(), cb: null, pt: 0, pz: 0 }; "
			+ " bcX.ms = function() { var bcN = Date.now(); return bcN - bcX.t0 - bcX.pt - (bcX.pz ? bcN - bcX.pz : 0); }; "
			+ " bcX.pause = function(bcP) { try { if (bcP && !bcX.pz && bcR.state === 'recording') { bcR.pause(); bcX.pz = Date.now(); } "
			+ "  else if (!bcP && bcX.pz) { bcR.resume(); bcX.pt += Date.now() - bcX.pz; bcX.pz = 0; } } catch (bcE) {} }; "
			+ " bcR.ondataavailable = function(bcE) { if (bcE.data && bcE.data.size) bcX.ch.push(bcE.data); }; "
			+ " bcR.onstop = function() { var bcCb = bcX.cb; bcX.cb = null; if (bcCb) bcCb(new Blob(bcX.ch, { type: bcSrc.t }), bcX.ms()); bcX.ch = []; }; "
			+ " bcR.onerror = function() { try { if (bcR.state !== 'inactive') bcR.stop(); } catch (bcE) {} }; "
			+ " bcX.fin = function(bcCb) { bcX.cb = bcCb; try { if (bcR.state === 'inactive') bcR.onstop(); else bcR.stop(); } catch (bcE) { bcR.onstop(); } }; "
			+ " bcX.drop = function() { bcX.cb = null; bcX.ch = []; bcR.ondataavailable = null; try { if (bcR.state !== 'inactive') bcR.stop(); } catch (bcE) {} }; "
			+ " bcR.start(1000); "
			+ " return bcX; "
			+ "}; "
			// a recorded WebM has no length in it, so most players can't seek it: write the length in
			+ "bcV.fix = function(bcB, bcMs, bcCb) { "
			+ " if (!/webm/.test(bcB.type)) { bcCb(bcB); return; } "
			+ " bcB.slice(0, Math.min(bcB.size, 262144)).arrayBuffer().then(function(bcAb) { "
			+ "  var bcD = new Uint8Array(bcAb), bcN = bcD.length; "
			+ "  var bcLen = function(bcP) { for (var bcI = 0; bcI < 8; bcI++) if (bcD[bcP] & (0x80 >> bcI)) return bcI + 1; return 0; }; "
			+ "  var bcNum = function(bcP, bcL) { var bcV2 = bcD[bcP] & (0xFF >> bcL); for (var bcI = 1; bcI < bcL; bcI++) bcV2 = bcV2 * 256 + bcD[bcP + bcI]; return bcV2; }; "
			+ "  var bcFind = function(bcA, bcB2, bcC, bcD2, bcFrom) { for (var bcP = bcFrom; bcP < bcN - 4; bcP++) if (bcD[bcP] === bcA && bcD[bcP + 1] === bcB2 && bcD[bcP + 2] === bcC && bcD[bcP + 3] === bcD2) return bcP; return -1; }; "
			+ "  var bcSeg = bcFind(0x18, 0x53, 0x80, 0x67, 0), bcInf = bcFind(0x15, 0x49, 0xA9, 0x66, 0); "
			+ "  if (bcSeg < 0 || bcInf < bcSeg) { bcCb(bcB); return; } "
			+ "  var bcSl = bcLen(bcSeg + 4), bcUnk = true; "
			+ "  for (var bcI = 0; bcI < bcSl; bcI++) if (bcD[bcSeg + 4 + bcI] !== (bcI === 0 ? (0xFF >> bcSl) | (0x80 >> (bcSl - 1)) : 0xFF)) bcUnk = false; "
			+ "  var bcIl = bcLen(bcInf + 4); if (!bcIl) { bcCb(bcB); return; } "
			+ "  var bcStart = bcInf + 4 + bcIl, bcEnd = bcStart + bcNum(bcInf + 4, bcIl); "
			+ "  if (bcEnd > bcN) { bcCb(bcB); return; } "
			+ "  var bcScale = 1000000, bcP = bcStart; "
			+ "  while (bcP < bcEnd) { "
			+ "   var bcKl = bcLen(bcP); if (!bcKl) break; "
			+ "   var bcIdv = 0; for (var bcJ = 0; bcJ < bcKl; bcJ++) bcIdv = bcIdv * 256 + bcD[bcP + bcJ]; "
			+ "   var bcZl = bcLen(bcP + bcKl); if (!bcZl) break; "
			+ "   var bcZ = bcNum(bcP + bcKl, bcZl), bcQ = bcP + bcKl + bcZl; "
			+ "   if (bcIdv === 0x4489) { bcCb(bcB); return; } "
			+ "   if (bcIdv === 0x2AD7B1) { bcScale = 0; for (var bcJ2 = 0; bcJ2 < bcZ; bcJ2++) bcScale = bcScale * 256 + bcD[bcQ + bcJ2]; } "
			+ "   bcP = bcQ + bcZ; "
			+ "  } "
			+ "  var bcDur = new Uint8Array(11); bcDur[0] = 0x44; bcDur[1] = 0x89; bcDur[2] = 0x88; "
			+ "  new DataView(bcDur.buffer).setFloat64(3, bcMs * 1000000 / (bcScale || 1000000)); "
			+ "  var bcNs = bcEnd - bcStart + 11, bcHd = new Uint8Array(8); bcHd[0] = 0x01; "
			+ "  for (var bcK = 7; bcK > 0; bcK--) { bcHd[bcK] = bcNs % 256; bcNs = Math.floor(bcNs / 256); } "
			+ "  var bcParts = []; "
			+ "  if (bcUnk) bcParts.push(bcD.subarray(0, bcInf)); "
			+ "  else { "
			+ "   var bcSs = bcNum(bcSeg + 4, bcSl) + (8 - bcIl) + 11, bcSh = new Uint8Array(8); bcSh[0] = 0x01; "
			+ "   for (var bcK2 = 7; bcK2 > 0; bcK2--) { bcSh[bcK2] = bcSs % 256; bcSs = Math.floor(bcSs / 256); } "
			+ "   bcParts.push(bcD.subarray(0, bcSeg + 4), bcSh, bcD.subarray(bcSeg + 4 + bcSl, bcInf)); "
			+ "  } "
			+ "  bcParts.push(new Uint8Array([0x15, 0x49, 0xA9, 0x66]), bcHd, bcD.subarray(bcStart, bcEnd), bcDur, bcB.slice(bcEnd)); "
			+ "  bcCb(new Blob(bcParts, { type: bcB.type })); "
			+ " }, function() { bcCb(bcB); }); "
			+ "}; "
			// a small picture from a stream (a WebGL canvas can't be read back later)
			+ "bcV.pic = function(bcS, bcW, bcH, bcWait, bcCb) { "
			+ " var bcVid = document.createElement('video'), bcDone = false; bcVid.muted = true; bcVid.playsInline = true; "
			+ " var bcGo = function() { if (bcDone) return; bcDone = true; var bcOut = null; "
			+ "  try { var bcTw = 320, bcTh = Math.max(1, Math.round(320 * bcH / bcW)); var bcC = document.createElement('canvas'); bcC.width = bcTw; bcC.height = bcTh; "
			+ "   bcC.getContext('2d').drawImage(bcVid, 0, 0, bcTw, bcTh); bcOut = bcC; } catch (bcE) {} "
			+ "  try { bcVid.pause(); bcVid.srcObject = null; } catch (bcE) {} "
			+ "  if (!bcOut) { bcCb(null); return; } bcOut.toBlob(function(bcPb) { bcCb(bcPb); }, 'image/jpeg', 0.82); }; "
			+ " try { bcVid.srcObject = new MediaStream(bcS.getVideoTracks()); bcVid.play().catch(function() {}); } catch (bcE) { bcCb(null); return; } "
			+ " if (bcWait < 500) bcVid.addEventListener('loadeddata', function() { setTimeout(bcGo, 80); }); "
			+ " setTimeout(bcGo, bcWait < 500 ? 700 : bcWait); "
			+ "}; "
			// keeps a finished clip in the library (and with dl also downloads it)
			+ "bcV.keep = function(bcB, bcMs, bcW, bcH, bcTh, bcDl, bcKind) { "
			+ " bcV.fix(bcB, bcMs, function(bcF) { bcV.open(function(bcDb) { "
			+ "  var bcId = Date.now() - Math.round(bcMs), bcDur = bcMs / 1000; "
			+ "  if (!bcDb || !bcF.size) { bcV.done.push(JSON.stringify({ err: 1, kind: bcKind })); return; } "
			+ "  if (bcDl) { var bcU = URL.createObjectURL(bcF), bcA = document.createElement('a'); bcA.href = bcU; "
			+ "   bcA.download = (typeof bcDl === 'string' ? bcDl : 'borealis-recording') + '-' + new Date(bcId).toISOString().slice(0, 19).replace(/[:T]/g, '-') + bcV.ext(bcF.type); "
			+ "   bcA.style.display = 'none'; document.body.appendChild(bcA); bcA.click(); setTimeout(function() { URL.revokeObjectURL(bcU); bcA.remove(); }, 4000); } "
			+ "  var bcTx = bcDb.transaction('clips', 'readwrite'); "
			+ "  bcTx.objectStore('clips').put({ id: bcId, dur: bcDur, w: bcW, h: bcH, size: bcF.size, vid: bcF, th: bcTh, t: bcF.type }); "
			+ "  bcTx.oncomplete = function() { bcV.list = null; bcV.ver++; bcV.done.push(JSON.stringify({ id: bcId, dur: bcDur, size: bcF.size, kind: bcKind, ext: bcV.ext(bcF.type) })); }; "
			+ "  bcTx.onerror = function() { bcV.done.push(JSON.stringify({ err: 2, kind: bcKind })); }; }); }); "
			+ "}; "
			+ "}";

	private static final String BRD_INIT = "var bcRd = window.__bcRender || (window.__bcRender = { st: 0, err: null, n: 0 }); "
			+ "if (!bcRd.mux) { "
			+ "bcRd.cat = function(bcParts) { var bcN = 0, bcI; for (bcI = 0; bcI < bcParts.length; bcI++) bcN += bcParts[bcI].length; "
			+ " var bcO = new Uint8Array(bcN), bcP = 0; for (bcI = 0; bcI < bcParts.length; bcI++) { bcO.set(bcParts[bcI], bcP); bcP += bcParts[bcI].length; } return bcO; }; "
			+ "bcRd.u32 = function(bcV) { return new Uint8Array([(bcV >>> 24) & 255, (bcV >>> 16) & 255, (bcV >>> 8) & 255, bcV & 255]); }; "
			+ "bcRd.u16 = function(bcV) { return new Uint8Array([(bcV >>> 8) & 255, bcV & 255]); }; "
			+ "bcRd.str = function(bcS) { var bcO = new Uint8Array(bcS.length); for (var bcI = 0; bcI < bcS.length; bcI++) bcO[bcI] = bcS.charCodeAt(bcI) & 255; return bcO; }; "
			+ "bcRd.zeros = function(bcN) { return new Uint8Array(bcN); }; "
			+ "bcRd.box = function(bcT, bcParts) { var bcB = bcRd.cat(bcParts); return bcRd.cat([bcRd.u32(bcB.length + 8), bcRd.str(bcT), bcB]); }; "
			+ "bcRd.full = function(bcT, bcVer, bcFl, bcParts) { return bcRd.box(bcT, [new Uint8Array([bcVer, (bcFl >> 16) & 255, (bcFl >> 8) & 255, bcFl & 255])].concat(bcParts)); }; "
			+ "bcRd.mp4 = function(bcCh, bcDesc, bcW, bcH, bcFps) { "
			+ " var bcN = bcCh.length, bcI, bcSize = 0; "
			+ " for (bcI = 0; bcI < bcN; bcI++) bcSize += bcCh[bcI].d.length; "
			+ " var bcScale = bcFps * 1000, bcDelta = 1000, bcDur = bcN * bcDelta, bcMs = Math.round(bcN * 1000 / bcFps); "
			+ " var bcFtyp = bcRd.box('ftyp', [bcRd.str('isom'), bcRd.u32(512), bcRd.str('isomiso2avc1mp41')]); "
			+ " var bcMdatHead = bcRd.cat([bcRd.u32(bcSize + 8), bcRd.str('mdat')]); "
			+ " var bcDataAt = bcFtyp.length + 8; "
			+ " var bcMatrix = bcRd.cat([bcRd.u32(0x10000), bcRd.u32(0), bcRd.u32(0), bcRd.u32(0), bcRd.u32(0x10000), bcRd.u32(0), bcRd.u32(0), bcRd.u32(0), bcRd.u32(0x40000000)]); "
			+ " var bcMvhd = bcRd.full('mvhd', 0, 0, [bcRd.u32(0), bcRd.u32(0), bcRd.u32(1000), bcRd.u32(bcMs), bcRd.u32(0x10000), bcRd.u16(0x100), bcRd.zeros(10), bcMatrix, bcRd.zeros(24), bcRd.u32(2)]); "
			+ " var bcTkhd = bcRd.full('tkhd', 0, 3, [bcRd.u32(0), bcRd.u32(0), bcRd.u32(1), bcRd.u32(0), bcRd.u32(bcMs), bcRd.zeros(8), bcRd.u16(0), bcRd.u16(0), bcRd.u16(0), bcRd.u16(0), bcMatrix, bcRd.u32(bcW * 65536), bcRd.u32(bcH * 65536)]); "
			+ " var bcMdhd = bcRd.full('mdhd', 0, 0, [bcRd.u32(0), bcRd.u32(0), bcRd.u32(bcScale), bcRd.u32(bcDur), bcRd.u16(0x55C4), bcRd.u16(0)]); "
			+ " var bcHdlr = bcRd.full('hdlr', 0, 0, [bcRd.u32(0), bcRd.str('vide'), bcRd.zeros(12), bcRd.str('Borealis video'), bcRd.zeros(1)]); "
			+ " var bcVmhd = bcRd.full('vmhd', 0, 1, [bcRd.zeros(8)]); "
			+ " var bcDinf = bcRd.box('dinf', [bcRd.full('dref', 0, 0, [bcRd.u32(1), bcRd.full('url ', 0, 1, [])])]); "
			+ " var bcName = bcRd.zeros(32); "
			+ " var bcAvc1 = bcRd.box('avc1', [bcRd.zeros(6), bcRd.u16(1), bcRd.zeros(16), bcRd.u16(bcW), bcRd.u16(bcH), bcRd.u32(0x480000), bcRd.u32(0x480000), bcRd.u32(0), bcRd.u16(1), bcName, bcRd.u16(0x18), bcRd.u16(0xFFFF), "
			+ "  bcRd.box('avcC', [bcDesc])]); "
			+ " var bcStsd = bcRd.full('stsd', 0, 0, [bcRd.u32(1), bcAvc1]); "
			+ " var bcStts = bcRd.full('stts', 0, 0, [bcRd.u32(1), bcRd.u32(bcN), bcRd.u32(bcDelta)]); "
			+ " var bcKeys = []; for (bcI = 0; bcI < bcN; bcI++) if (bcCh[bcI].k) bcKeys.push(bcRd.u32(bcI + 1)); "
			+ " var bcStss = bcRd.full('stss', 0, 0, [bcRd.u32(bcKeys.length)].concat(bcKeys)); "
			+ " var bcStsc = bcRd.full('stsc', 0, 0, [bcRd.u32(1), bcRd.u32(1), bcRd.u32(bcN), bcRd.u32(1)]); "
			+ " var bcSz = new Uint8Array(bcN * 4), bcDv = new DataView(bcSz.buffer); for (bcI = 0; bcI < bcN; bcI++) bcDv.setUint32(bcI * 4, bcCh[bcI].d.length); "
			+ " var bcStsz = bcRd.full('stsz', 0, 0, [bcRd.u32(0), bcRd.u32(bcN), bcSz]); "
			+ " var bcStco = bcRd.full('stco', 0, 0, [bcRd.u32(1), bcRd.u32(bcDataAt)]); "
			+ " var bcStbl = bcRd.box('stbl', [bcStsd, bcStts, bcStss, bcStsc, bcStsz, bcStco]); "
			+ " var bcMinf = bcRd.box('minf', [bcVmhd, bcDinf, bcStbl]); "
			+ " var bcMdia = bcRd.box('mdia', [bcMdhd, bcHdlr, bcMinf]); "
			+ " var bcTrak = bcRd.box('trak', [bcTkhd, bcMdia]); "
			+ " var bcMoov = bcRd.box('moov', [bcMvhd, bcTrak]); "
			+ " var bcParts = [bcFtyp, bcMdatHead]; for (bcI = 0; bcI < bcN; bcI++) bcParts.push(bcCh[bcI].d); bcParts.push(bcMoov); "
			+ " return new Blob(bcParts, { type: 'video/mp4' }); "
			+ "}; "
			+ "bcRd.vint = function(bcN) { var bcO = new Uint8Array(8); bcO[0] = 1; for (var bcK = 7; bcK > 0; bcK--) { bcO[bcK] = bcN % 256; bcN = Math.floor(bcN / 256); } return bcO; }; "
			+ "bcRd.ebml = function(bcId, bcData) { var bcIb = []; while (bcId > 0) { bcIb.unshift(bcId & 255); bcId = Math.floor(bcId / 256); } "
			+ " var bcD = bcData instanceof Uint8Array ? bcData : bcRd.cat(bcData); return bcRd.cat([new Uint8Array(bcIb), bcRd.vint(bcD.length), bcD]); }; "
			+ "bcRd.uint = function(bcV) { var bcB = []; do { bcB.unshift(bcV % 256); bcV = Math.floor(bcV / 256); } while (bcV > 0); return new Uint8Array(bcB); }; "
			+ "bcRd.f64 = function(bcV) { var bcO = new Uint8Array(8); new DataView(bcO.buffer).setFloat64(0, bcV); return bcO; }; "
			+ "bcRd.webm = function(bcCh, bcCodec, bcW, bcH, bcFps) { "
			+ " var bcN = bcCh.length, bcI, bcMs = bcN * 1000 / bcFps; "
			+ " var bcHead = bcRd.ebml(0x1A45DFA3, [bcRd.ebml(0x4286, bcRd.uint(1)), bcRd.ebml(0x42F7, bcRd.uint(1)), bcRd.ebml(0x42F2, bcRd.uint(4)), bcRd.ebml(0x42F3, bcRd.uint(8)), "
			+ "  bcRd.ebml(0x4282, bcRd.str('webm')), bcRd.ebml(0x4287, bcRd.uint(4)), bcRd.ebml(0x4285, bcRd.uint(2))]); "
			+ " var bcInfo = bcRd.ebml(0x1549A966, [bcRd.ebml(0x2AD7B1, bcRd.uint(1000000)), bcRd.ebml(0x4D80, bcRd.str('Borealis')), bcRd.ebml(0x5741, bcRd.str('Borealis')), bcRd.ebml(0x4489, bcRd.f64(bcMs))]); "
			+ " var bcTracks = bcRd.ebml(0x1654AE6B, [bcRd.ebml(0xAE, [bcRd.ebml(0xD7, bcRd.uint(1)), bcRd.ebml(0x73C5, bcRd.uint(1)), bcRd.ebml(0x83, bcRd.uint(1)), bcRd.ebml(0x9C, bcRd.uint(0)), "
			+ "  bcRd.ebml(0x86, bcRd.str(/^vp8/.test(bcCodec) ? 'V_VP8' : 'V_VP9')), bcRd.ebml(0x23E383, bcRd.uint(Math.round(1e9 / bcFps))), "
			+ "  bcRd.ebml(0xE0, [bcRd.ebml(0xB0, bcRd.uint(bcW)), bcRd.ebml(0xBA, bcRd.uint(bcH))])])]); "
			+ " var bcClusters = [], bcCues = [], bcPos = bcInfo.length + bcTracks.length, bcCur = null, bcStart = 0; "
			+ " var bcFlush = function() { if (!bcCur) return; var bcC = bcRd.ebml(0x1F43B675, bcCur); bcCues.push(bcRd.ebml(0xBB, [bcRd.ebml(0xB3, bcRd.uint(bcStart)), "
			+ "  bcRd.ebml(0xB7, [bcRd.ebml(0xF7, bcRd.uint(1)), bcRd.ebml(0xF1, bcRd.uint(bcPos))])])); bcPos += bcC.length; bcClusters.push(bcC); bcCur = null; }; "
			+ " for (bcI = 0; bcI < bcN; bcI++) { "
			+ "  var bcT = Math.round(bcI * 1000 / bcFps); "
			+ "  if (!bcCur || bcCh[bcI].k || bcT - bcStart > 30000) { bcFlush(); bcStart = bcT; bcCur = [bcRd.ebml(0xE7, bcRd.uint(bcT))]; } "
			+ "  var bcRel = bcT - bcStart, bcBh = new Uint8Array([0x81, (bcRel >> 8) & 255, bcRel & 255, bcCh[bcI].k ? 0x80 : 0]); "
			+ "  bcCur.push(bcRd.ebml(0xA3, bcRd.cat([bcBh, bcCh[bcI].d]))); "
			+ " } "
			+ " bcFlush(); "
			+ " var bcCueEl = bcRd.ebml(0x1C53BB6B, bcCues); "
			+ " var bcBody = [bcInfo, bcTracks].concat(bcClusters).concat([bcCueEl]), bcLen = 0; for (bcI = 0; bcI < bcBody.length; bcI++) bcLen += bcBody[bcI].length; "
			+ " return new Blob([bcHead, bcRd.cat([new Uint8Array([0x18, 0x53, 0x80, 0x67]), bcRd.vint(bcLen)])].concat(bcBody), { type: 'video/webm' }); "
			+ "}; "
			+ "bcRd.mux = function() { var bcO = bcRd.o; "
			+ " return bcRd.fmt === 'mp4' ? bcRd.mp4(bcRd.chunks, bcRd.desc || new Uint8Array(0), bcO.w, bcO.h, bcO.fps) : bcRd.webm(bcRd.chunks, bcRd.codec, bcO.w, bcO.h, bcO.fps); }; "
			+ "bcRd.start = function(bcO) { "
			+ " bcRd.o = bcO; bcRd.th = null; bcRd.want = -1; bcRd.cancelReq = false; bcRd.blob = null; bcRd.chunks = []; bcRd.desc = null; bcRd.n = 0; bcRd.err = null; bcRd.enc = null; bcRd.st = 1; bcRd.res = null; "
			+ " if (!window.VideoEncoder || !window.VideoFrame) { bcRd.st = -1; bcRd.err = 'This browser has no video encoder (WebCodecs)'; return; } "
			+ " var bcCv = document.createElement('canvas'); bcCv.width = bcO.w; bcCv.height = bcO.h; bcRd.cv = bcCv; bcRd.g = bcCv.getContext('2d'); "
			+ " var bcList = bcO.codec === 'vp9' ? [['vp09.00.41.08', 'webm'], ['vp09.00.10.08', 'webm'], ['vp8', 'webm']] "
			+ "  : [['avc1.640033', 'mp4'], ['avc1.4d0033', 'mp4'], ['avc1.42e033', 'mp4'], ['avc1.42e01f', 'mp4'], ['vp09.00.41.08', 'webm'], ['vp8', 'webm']]; "
			+ " var bcTry = function(bcI) { "
			+ "  if (bcRd.st !== 1) return; "
			+ "  if (bcI >= bcList.length) { bcRd.st = -1; bcRd.err = 'This browser cannot encode video at ' + bcO.w + 'x' + bcO.h; return; } "
			+ "  var bcCfg = { codec: bcList[bcI][0], width: bcO.w, height: bcO.h, bitrate: bcO.bps, framerate: bcO.fps }; "
			+ "  if (/^avc/.test(bcCfg.codec)) bcCfg.avc = { format: 'avc' }; "
			+ "  VideoEncoder.isConfigSupported(bcCfg).then(function(bcR) { "
			+ "   if (bcRd.st !== 1) return; "
			+ "   if (!bcR || !bcR.supported) { bcTry(bcI + 1); return; } "
			+ "   try { "
			+ "    var bcE = new VideoEncoder({ output: function(bcC, bcM) { "
			+ "      var bcD = new Uint8Array(bcC.byteLength); bcC.copyTo(bcD); bcRd.chunks.push({ d: bcD, k: bcC.type === 'key' }); "
			+ "      if (!bcRd.desc && bcM && bcM.decoderConfig && bcM.decoderConfig.description) { var bcB = bcM.decoderConfig.description; "
			+ "       bcRd.desc = bcB instanceof ArrayBuffer ? new Uint8Array(bcB.slice(0)) : new Uint8Array(bcB.buffer.slice(bcB.byteOffset, bcB.byteOffset + bcB.byteLength)); } }, "
			+ "     error: function(bcX) { bcRd.st = -1; bcRd.err = 'Encoder: ' + (bcX && bcX.message || bcX); } }); "
			+ "    bcE.configure(bcCfg); bcRd.enc = bcE; bcRd.fmt = bcList[bcI][1]; bcRd.codec = bcCfg.codec; bcRd.st = 2; "
			+ "   } catch (bcX) { bcTry(bcI + 1); } "
			+ "  }, function() { bcTry(bcI + 1); }); "
			+ " }; "
			+ " bcTry(0); "
			+ "}; "
			+ "bcRd.frame = function(bcSrc, bcIdx) { "
			+ " if (bcRd.st !== 2) return false; "
			+ " var bcO = bcRd.o, bcG = bcRd.g, bcSw = bcSrc.width, bcSh = bcSrc.height; "
			+ " try { "
			+ "  var bcF; "
			+ "  if (bcSw === bcO.w && bcSh === bcO.h) bcF = new VideoFrame(bcSrc, { timestamp: Math.round(bcIdx * 1e6 / bcO.fps), duration: Math.round(1e6 / bcO.fps) }); "
			+ "  else { bcG.fillStyle = '#000'; bcG.fillRect(0, 0, bcO.w, bcO.h); var bcS = Math.min(bcO.w / bcSw, bcO.h / bcSh), bcDw = bcSw * bcS, bcDh = bcSh * bcS; "
			+ "   bcG.drawImage(bcSrc, (bcO.w - bcDw) / 2, (bcO.h - bcDh) / 2, bcDw, bcDh); "
			+ "   bcF = new VideoFrame(bcRd.cv, { timestamp: Math.round(bcIdx * 1e6 / bcO.fps), duration: Math.round(1e6 / bcO.fps) }); } "
			+ "  if (bcIdx === 0) { try { var bcTc = document.createElement('canvas'); bcTc.width = 320; bcTc.height = Math.max(1, Math.round(320 * bcO.h / bcO.w)); "
			+ "   bcTc.getContext('2d').drawImage(bcF, 0, 0, bcTc.width, bcTc.height); bcTc.toBlob(function(bcPb) { bcRd.th = bcPb; }, 'image/jpeg', 0.82); } catch (bcX) {} } "
			+ "  bcRd.enc.encode(bcF, { keyFrame: bcIdx % Math.max(1, Math.round(bcO.fps * 2)) === 0 }); bcF.close(); bcRd.n = bcIdx + 1; return true; "
			+ " } catch (bcX) { bcRd.st = -1; bcRd.err = 'Frame: ' + (bcX && bcX.message || bcX); return false; } "
			+ "}; "
			+ "bcRd.ui = function(bcT, bcL, bcF) { "
			+ " var bcD = bcRd.uiEl; "
			+ " if (!bcD) { bcD = document.createElement('div'); "
			+ "  bcD.style.cssText = 'position:fixed;left:50%;bottom:28px;transform:translateX(-50%);z-index:2147483000;background:rgba(14,15,20,0.94);color:#ECEDF2;' "
			+ "   + 'font:13px system-ui,sans-serif;padding:12px 16px;border-radius:12px;min-width:300px;box-shadow:0 6px 24px rgba(0,0,0,0.5);border:1px solid #252833'; "
			+ "  var bcA = document.createElement('div'); bcA.style.cssText = 'font-weight:600;margin-bottom:3px'; bcD.appendChild(bcA); "
			+ "  var bcB = document.createElement('div'); bcB.style.cssText = 'color:#8C90A0;margin-bottom:9px;font-size:12px'; bcD.appendChild(bcB); "
			+ "  var bcBar = document.createElement('div'); bcBar.style.cssText = 'background:#2A2D38;height:6px;border-radius:3px;overflow:hidden'; bcD.appendChild(bcBar); "
			+ "  var bcIn = document.createElement('div'); bcIn.style.cssText = 'height:6px;width:0;background:linear-gradient(90deg,#8B5CF6,#3DD68C)'; bcBar.appendChild(bcIn); "
			+ "  var bcC = document.createElement('button'); bcC.textContent = 'Cancel'; "
			+ "  bcC.style.cssText = 'margin-top:10px;background:#23252F;color:#ECEDF2;border:1px solid #353846;border-radius:7px;padding:5px 14px;cursor:pointer;font:12px system-ui,sans-serif'; "
			+ "  bcC.onclick = function(bcE) { bcE.preventDefault(); bcE.stopPropagation(); bcRd.cancelReq = true; }; "
			+ "  bcC.onmousedown = function(bcE) { bcE.stopPropagation(); }; "
			+ "  bcD.appendChild(bcC); document.body.appendChild(bcD); bcRd.uiEl = bcD; bcRd.uiT = bcA; bcRd.uiL = bcB; bcRd.uiB = bcIn; bcRd.uiC = bcC; } "
			+ " bcRd.uiT.textContent = bcT; bcRd.uiL.textContent = bcL; bcRd.uiB.style.width = Math.round(Math.max(0, Math.min(1, bcF)) * 100) + '%'; "
			+ "}; "
			+ "bcRd.uiClose = function() { if (bcRd.uiEl) { try { bcRd.uiEl.remove(); } catch (bcX) {} } bcRd.uiEl = null; }; "
			+ "bcRd.busy = function() { return bcRd.enc && bcRd.st === 2 ? bcRd.enc.encodeQueueSize : 0; }; "
			+ "bcRd.cancel = function() { try { if (bcRd.enc && bcRd.enc.state !== 'closed') bcRd.enc.close(); } catch (bcX) {} bcRd.enc = null; bcRd.chunks = []; bcRd.st = 0; }; "
			+ "bcRd.finish = function(bcKeep) { "
			+ " if (bcRd.st !== 2) return; "
			+ " bcRd.st = 3; "
			+ " bcRd.enc.flush().then(function() { "
			+ "  try { bcRd.enc.close(); } catch (bcX) {} "
			+ "  var bcB = bcRd.mux(), bcO = bcRd.o; bcRd.chunks = []; "
			+ "  bcRd.res = { size: bcB.size, fmt: bcRd.fmt, codec: bcRd.codec, frames: bcRd.n }; "
			+ "  bcRd.blob = bcB; bcRd.st = 4; "
			+ "  if (bcKeep) bcKeep(bcB, bcRd.n * 1000 / bcO.fps, bcO); "
			+ " }, function(bcX) { bcRd.st = -1; bcRd.err = 'Encoder: ' + (bcX && bcX.message || bcX); }); "
			+ "}; "
			+ "} ";

	// Borealis replay rendering: frame by frame with WebCodecs, written into MP4 (H.264) or WebM (VP9)
	@JSBody(params = { "opts" }, script = BRD_INIT + "bcRd.start(JSON.parse(opts));")
	public static native void bcRenderStart(String opts);

	/** 0 idle, 1 starting, 2 encoding, 3 finishing, 4 done, -1 failed. */
	@JSBody(params = {}, script = BRD_INIT + "return bcRd.st;")
	public static native int bcRenderState();

	@JSBody(params = {}, script = BRD_INIT + "return bcRd.err || null;")
	public static native String bcRenderError();

	@JSBody(params = {}, script = BRD_INIT + "return bcRd.res ? JSON.stringify(bcRd.res) : null;")
	public static native String bcRenderResult();

	/** The next frame drawn on the page is frame {@code i} of the video. */
	@JSBody(params = { "i" }, script = BRD_INIT + "bcRd.want = i;")
	public static native void bcRenderMark(int i);

	/** Frames handed to the encoder so far. */
	@JSBody(params = {}, script = BRD_INIT + "return bcRd.n;")
	public static native int bcRenderFrames();

	@JSBody(params = {}, script = BRD_INIT + "return bcRd.busy();")
	public static native int bcRenderBusy();

	/** Right after the game's picture is copied onto the page (PlatformInput.update). */
	@JSBody(params = { "cvs" }, script = "var bcRd = window.__bcRender; if (bcRd && bcRd.want >= 0 && bcRd.frame) { var bcI = bcRd.want; bcRd.want = -1; bcRd.frame(cvs, bcI); }")
	public static native void bcRenderAfterFlip(HTMLCanvasElement cvs);

	/** Finishes the video: it goes into the clips library (and is downloaded with a name). */
	@JSBody(params = { "dl" }, script = BRD_INIT + BV_INIT + BV_REC
			+ "bcRd.finish(function(bcB, bcMs, bcO) { bcV.keep(bcB, bcMs, bcO.w, bcO.h, bcRd.th || null, dl || false, 'render'); });")
	public static native void bcRenderFinish(String dl);

	@JSBody(params = {}, script = BRD_INIT + "bcRd.cancel(); bcRd.uiClose();")
	public static native void bcRenderCancel();

	@JSBody(params = { "t", "l", "f" }, script = BRD_INIT + "bcRd.ui(t, l, f);")
	public static native void bcRenderUi(String t, String l, double f);

	@JSBody(params = {}, script = BRD_INIT + "bcRd.uiClose();")
	public static native void bcRenderUiClose();

	@JSBody(params = {}, script = BRD_INIT + "var bcC = bcRd.cancelReq; bcRd.cancelReq = false; return !!bcC;")
	public static native boolean bcRenderCancelAsked();

	@JSBody(params = {}, script = "return !!(window.VideoEncoder && window.VideoFrame);")
	public static native boolean bcRenderSupported();

	@JSBody(params = { "cvs", "aud", "opts", "dl" }, script = BV_INIT + BV_REC
			+ "if (bcV.rec) return false;"
			+ "try { if (!window.MediaRecorder || !cvs.captureStream) return false;"
			+ " var bcSrc = bcV.src(cvs, aud, JSON.parse(opts)), bcX = bcV.mk(bcSrc);"
			+ " var bcRec = { x: bcX, src: bcSrc, t0: bcX.t0, th: null, stopping: false, dl: dl }; bcV.rec = bcRec;"
			+ " bcV.pic(bcSrc.s, bcSrc.w, bcSrc.h, 800, function(bcP) { bcRec.th = bcP; });"
			+ " return true; } catch (bcE) { bcV.rec = null; return false; }")
	private static native boolean bcClipStart0(HTMLCanvasElement cvs, org.teavm.jso.JSObject aud, String opts, String dl);

	@JSBody(params = {}, script = BV_INIT + BV_REC
			+ "var bcR = bcV.rec; if (!bcR || bcR.stopping) return; bcR.stopping = true;"
			+ "bcR.x.fin(function(bcB, bcMs) { var bcGo = function() { bcV.end(bcR.src); bcV.rec = null;"
			+ " bcV.keep(bcB, bcMs, bcR.src.w, bcR.src.h, bcR.th, bcR.dl || null, 'clip'); };"
			+ " if (bcR.th) bcGo(); else setTimeout(bcGo, 900); });")
	private static native void bcClipStop0();

	/** What Record Screen (in Options) uses: set from the Clips settings. */
	public static int clipFps = 60, clipLevel = 2, clipFormat = 0;
	public static boolean clipSound = true;
	/** All the Clips video/audio settings as JSON (fps, lv, mbps, res, fmt, codec, akbps, mic, micVol), set by the Clips module. */
	public static String clipOpts = "{}";
	/** Instant replay's settings (no microphone). */
	public static String replayOpts = "{}";
	/** Game sound volume in recordings (0-2). */
	public static float clipGameVol = 1.0F;

	private static boolean clipAudio, replayAudio;

	private static org.teavm.jso.JSObject recAudio(boolean sound) {
		if (!sound) return null;
		try {
			org.teavm.jso.JSObject st = PlatformAudio.initRecordingStream(clipGameVol, 0.0F);
			PlatformAudio.setRecordingGameVolume(clipGameVol);
			return st;
		} catch (Throwable t) {
			return null;
		}
	}

	private static void recAudioRelease() {
		if (!clipAudio && !replayAudio) {
			try {
				PlatformAudio.destroyRecordingStream();
			} catch (Throwable t) {
			}
		}
	}

	/**
	 * Starts recording the game into a clip; false if this browser can't (or it already is).
	 * level 0-3 (Low, Normal, High, Ultra), format 0 MP4 (when the browser can) or 1 WebM;
	 * with download the finished clip is also downloaded.
	 */
	/**
	 * Borealis render resolution: 0 Auto (at most one game pixel per screen point, so a 2x
	 * screen doesn't draw 4x the pixels), 1 Full (every screen pixel), or a scale like 0.75.
	 */
	public static void bcSetRenderScale(double scale) {
		PlatformInput.renderScale = scale;
	}

	public static boolean bcClipStart(int fps, int level, int format, boolean sound, boolean download) {
		return bcClipStart(clipOpts, sound, download ? "borealis-recording" : null);
	}

	/**
	 * Starts recording with the given settings (JSON, see {@link #clipOpts}). With a file
	 * name the finished video is also downloaded under that name.
	 */
	public static boolean bcClipStart(String opts, boolean sound, String downloadName) {
		if (canvas == null) return false;
		org.teavm.jso.JSObject aud = recAudio(sound);
		boolean ok;
		try {
			ok = bcClipStart0(canvas, aud, opts == null ? "{}" : opts, downloadName);
		} catch (Throwable t) {
			ok = false;
		}
		clipAudio = ok && aud != null;
		if (!ok) recAudioRelease();
		return ok;
	}

	/** Pauses or resumes the recording (paused time isn't in the video). */
	@JSBody(params = { "p" }, script = BV_INIT + "if (bcV.rec && !bcV.rec.stopping) bcV.rec.x.pause(p);")
	public static native void bcClipPause(boolean p);

	@JSBody(params = {}, script = BV_INIT + "return !!(bcV.rec && bcV.rec.x.pz);")
	public static native boolean bcClipPaused();

	/** Deletes the oldest clips so at most {@code keep} are left. */
	@JSBody(params = { "keep" }, script = BV_INIT
			+ "bcV.open(function(bcDb) { if (!bcDb) return; var bcQ = bcDb.transaction('clips', 'readonly').objectStore('clips').getAllKeys();"
			+ " bcQ.onsuccess = function() { var bcK = (bcQ.result || []).slice().sort(function(a, b) { return a - b; }); if (bcK.length <= keep) return;"
			+ "  var bcTx = bcDb.transaction('clips', 'readwrite'), bcSt = bcTx.objectStore('clips');"
			+ "  for (var bcI = 0; bcI < bcK.length - keep; bcI++) bcSt.delete(bcK[bcI]);"
			+ "  bcTx.oncomplete = function() { bcV.list = null; bcV.ver++; }; }; });")
	public static native void bcClipPrune(int keep);

	/** Stops recording; the clip is saved a moment later (see {@link #bcClipPollDone}). */
	public static void bcClipStop() {
		bcClipStop0();
		if (clipAudio) {
			clipAudio = false;
			recAudioRelease();
		}
	}

	/** Seconds since the recording started (0 when not recording). */
	@JSBody(params = {}, script = BV_INIT + "return bcV.rec ? bcV.rec.x.ms() / 1000 : 0;")
	public static native double bcClipElapsed();

	/** True if the recording was started from Record Screen (it downloads when it ends). */
	@JSBody(params = {}, script = BV_INIT + "return !!(bcV.rec && bcV.rec.dl);")
	public static native boolean bcClipIsScreenRecording();

	// Instant replay: two recorders take turns so one always holds at least the last few seconds

	@JSBody(params = { "cvs", "aud", "opts", "len" }, script = BV_INIT + BV_REC
			+ "if (bcV.rp) return true;"
			+ "try { if (!window.MediaRecorder || !cvs.captureStream) return false;"
			+ " var bcSrc = bcV.src(cvs, aud, JSON.parse(opts)), bcL = len * 1000, bcRp = { src: bcSrc, L: bcL, sl: [] }; bcV.rp = bcRp;"
			+ " bcRp.tick = function() { var bcNow = Date.now();"
			+ "  for (var bcI = bcRp.sl.length - 1; bcI >= 0; bcI--) if (bcNow - bcRp.sl[bcI].t0 >= 2 * bcL) { bcRp.sl[bcI].drop(); bcRp.sl.splice(bcI, 1); }"
			+ "  if (bcRp.sl.length === 0 || (bcRp.sl.length === 1 && bcNow - bcRp.sl[0].t0 >= bcL)) bcRp.sl.push(bcV.mk(bcSrc)); };"
			+ " bcRp.tick(); bcRp.iv = setInterval(bcRp.tick, 250); return true; } catch (bcE) { bcV.rp = null; return false; }")
	private static native boolean bcReplayStart0(HTMLCanvasElement cvs, org.teavm.jso.JSObject aud, String opts, int len);

	@JSBody(params = {}, script = BV_INIT + BV_REC
			+ "var bcRp = bcV.rp; if (!bcRp) return; bcV.rp = null; clearInterval(bcRp.iv);"
			+ "bcRp.sl.forEach(function(bcX) { bcX.drop(); }); setTimeout(function() { bcV.end(bcRp.src); }, 3000);")
	private static native void bcReplayStop0();

	/** Starts keeping the last {@code seconds} of the game, ready to save with {@link #bcReplaySave}. */
	public static boolean bcReplayStart(int fps, int level, int format, boolean sound, int seconds) {
		return bcReplayStart(replayOpts, sound, seconds);
	}

	public static boolean bcReplayStart(String opts, boolean sound, int seconds) {
		if (canvas == null) return false;
		if (bcReplayBuffered() >= 0) return true;
		org.teavm.jso.JSObject aud = recAudio(sound);
		boolean ok;
		try {
			ok = bcReplayStart0(canvas, aud, opts == null ? "{}" : opts, seconds);
		} catch (Throwable t) {
			ok = false;
		}
		replayAudio = ok && aud != null;
		if (!ok) recAudioRelease();
		return ok;
	}

	public static void bcReplayStop() {
		bcReplayStop0();
		if (replayAudio) {
			replayAudio = false;
			recAudioRelease();
		}
	}

	/** Saves what the replay holds as a clip (it comes back through {@link #bcClipPollDone}); false if it holds nothing yet. */
	@JSBody(params = {}, script = BV_INIT + BV_REC
			+ "var bcRp = bcV.rp; if (!bcRp || !bcRp.sl.length) return false;"
			+ "var bcX = bcRp.sl.shift(), bcSrc = bcRp.src; bcRp.tick();"
			+ "bcV.pic(bcSrc.s, bcSrc.w, bcSrc.h, 150, function(bcP) { bcX.fin(function(bcB, bcMs) { bcV.keep(bcB, bcMs, bcSrc.w, bcSrc.h, bcP, false, 'replay'); }); });"
			+ "return true;")
	public static native boolean bcReplaySave();

	/** Seconds the replay holds right now, or -1 when it's off. */
	@JSBody(params = {}, script = BV_INIT + "var bcRp = bcV.rp; if (!bcRp) return -1; if (!bcRp.sl.length) return 0; return (Date.now() - bcRp.sl[0].t0) / 1000;")
	public static native double bcReplayBuffered();

	/** 0 not recording, 1 recording, 2 saving. */
	@JSBody(params = {}, script = BV_INIT + "return bcV.rec ? (bcV.rec.stopping ? 2 : 1) : 0;")
	public static native int bcClipState();

	/** A just-saved clip as JSON {id,dur,size} (or {err}), or null. */
	@JSBody(params = {}, script = BV_INIT + "return bcV.done.length ? bcV.done.shift() : null;")
	public static native String bcClipPollDone();

	/** Shows (or with null hides) a small "REC" badge over the game. It's not part of the page's canvas, so it never ends up in the clip. */
	@JSBody(params = { "text" }, script = "var bcB = document.getElementById('bc-rec');"
			+ "if (text == null) { if (bcB) bcB.remove(); return; }"
			+ "if (!bcB) { bcB = document.createElement('div'); bcB.id = 'bc-rec';"
			+ " bcB.style.cssText = 'position:fixed;top:10px;left:50%;transform:translateX(-50%);z-index:2147482000;pointer-events:none;'"
			+ "  + 'background:rgba(12,14,20,0.82);color:#fff;font:600 13px/1 system-ui,sans-serif;padding:6px 11px 6px 9px;border-radius:999px;'"
			+ "  + 'display:flex;align-items:center;gap:7px;box-shadow:0 2px 10px rgba(0,0,0,0.4)';"
			+ " var bcD = document.createElement('span'); bcD.style.cssText = 'width:9px;height:9px;border-radius:50%;background:#ff3b3b;display:inline-block';"
			+ " var bcT = document.createElement('span'); bcB.appendChild(bcD); bcB.appendChild(bcT); document.body.appendChild(bcB); }"
			+ "bcB.lastChild.textContent = text; bcB.firstChild.style.opacity = (Date.now() / 500 | 0) % 2 ? '1' : '0.35';")
	public static native void bcClipBadge(String text);

	/** JSON list [{id,dur,w,h,size}] newest first, or null while it loads (call again). */
	@JSBody(params = {}, script = BV_INIT
			+ "if (bcV.failed) return '[]'; if (bcV.list) return bcV.list; if (bcV.loading) return null; bcV.loading = true;"
			+ "bcV.open(function(bcDb) { if (!bcDb) { bcV.list = '[]'; bcV.loading = false; return; } var bcOut = [];"
			+ " var bcQ = bcDb.transaction('clips', 'readonly').objectStore('clips').openCursor();"
			+ " bcQ.onsuccess = function() { var bcC = bcQ.result; if (bcC) { var bcX = bcC.value; bcOut.push({ id: bcX.id, dur: bcX.dur, w: bcX.w, h: bcX.h, size: bcX.size }); bcC.continue(); }"
			+ "  else { bcOut.reverse(); bcV.list = JSON.stringify(bcOut); bcV.loading = false; } };"
			+ " bcQ.onerror = function() { bcV.list = '[]'; bcV.loading = false; }; });"
			+ "return null;")
	public static native String bcClipList();

	/** Changes whenever a clip is added or removed. */
	@JSBody(params = {}, script = BV_INIT + "return bcV.ver;")
	public static native int bcClipVersion();

	/** Starts loading a clip's picture; poll {@link #bcClipThumbState}. */
	@JSBody(params = { "id" }, script = BV_INIT
			+ "if (bcV.d[id]) return; bcV.d[id] = { s: 0 };"
			+ "bcV.get(id, function(bcX) { if (!bcX || !bcX.th) { bcV.d[id] = { s: -1 }; return; }"
			+ " bcX.th.arrayBuffer().then(function(bcA) { bcV.d[id] = { s: 1, d: new Uint8Array(bcA) }; }, function() { bcV.d[id] = { s: -1 }; }); });")
	public static native void bcClipThumbLoad(double id);

	/** -1 failed (or none), 0 loading, 1 ready, 2 not asked. */
	@JSBody(params = { "id" }, script = BV_INIT + "var bcF = bcV.d[id]; return bcF ? bcF.s : 2;")
	public static native int bcClipThumbState(double id);

	@JSBody(params = { "id" }, script = BV_INIT + "var bcF = bcV.d[id]; if (!bcF || bcF.s !== 1) return null; delete bcV.d[id]; return bcF.d;")
	private static native org.teavm.jso.typedarrays.Uint8Array bcClipThumbTake0(double id);

	public static byte[] bcClipThumbTake(double id) {
		org.teavm.jso.typedarrays.Uint8Array a = bcClipThumbTake0(id);
		return a == null ? null : net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.wrapUnsignedByteArray(a);
	}

	@JSBody(params = { "id" }, script = BV_INIT
			+ "bcV.open(function(bcDb) { if (!bcDb) return; var bcTx = bcDb.transaction('clips', 'readwrite'); bcTx.objectStore('clips').delete(id);"
			+ " bcTx.oncomplete = function() { bcV.list = null; bcV.ver++; }; });")
	public static native void bcClipDelete(double id);

	@JSBody(params = { "id", "name" }, script = BV_INIT
			+ "bcV.get(id, function(bcX) { if (!bcX) return; var bcU = URL.createObjectURL(bcX.vid);"
			+ " var bcA = document.createElement('a'); bcA.href = bcU; bcA.download = name.replace(/\\.(webm|mp4)$/, '') + (/mp4/.test(bcX.vid.type || bcX.t || '') ? '.mp4' : '.webm'); bcA.style.display = 'none';"
			+ " document.body.appendChild(bcA); bcA.click(); setTimeout(function() { document.body.removeChild(bcA); URL.revokeObjectURL(bcU); }, 1500); });")
	public static native void bcClipDownload(double id, String name);

	/**
	 * Uploads a saved clip (video, or with {@code thumb} its picture) to the Friends relay as
	 * an attachment; the result comes back as a Friends "up" event with this tag.
	 */
	@JSBody(params = { "url", "msg", "tag", "id", "thumb" }, script = BC_INIT + BV_INIT
			+ "bcV.get(id, function(bcX) { var bcB = bcX ? (thumb ? bcX.th : bcX.vid) : null;"
			+ " if (!bcB) { bcK.q.push(JSON.stringify({ k: 'up', tag: tag, err: 'missing' })); return; }"
			+ " fetch(url + '?filename=' + (thumb ? 'clip.jpg' : /mp4/.test(bcB.type || '') ? 'clip.mp4' : 'clip.webm') + '&message=' + encodeURIComponent(msg), { method: 'PUT', body: bcB })"
			+ " .then(function(bcR) { if (!bcR.ok) throw bcR.status; return bcR.json(); }).then(function(bcJ) {"
			+ "  var bcA = bcJ.attachment ? bcJ.attachment.url : null; if (bcA) bcK.mPut(bcA, bcB);"
			+ "  bcK.q.push(JSON.stringify({ k: 'up', tag: tag, a: bcA }));"
			+ " }).catch(function(bcErr) { bcK.q.push(JSON.stringify({ k: 'up', tag: tag, err: String(bcErr) })); }); });")
	public static native void bcClipUpload(String url, String msg, String tag, double id, boolean thumb);

	/**
	 * Plays a video over the game: a saved clip ({@code id} > 0) or a link. Click outside it or
	 * press Esc to close; while it's open the game doesn't see the keyboard.
	 */
	@JSBody(params = { "url", "title", "id" }, script = BV_INIT
			+ "var bcOld = document.getElementById('bc-player'); if (bcOld && bcOld.bcClose) bcOld.bcClose();"
			+ "var bcO = document.createElement('div'); bcO.id = 'bc-player';"
			+ "bcO.style.cssText = 'position:fixed;left:0;top:0;right:0;bottom:0;z-index:2147483000;background:rgba(6,8,13,0.9);display:flex;'"
			+ " + 'flex-direction:column;align-items:center;justify-content:center;font-family:system-ui,sans-serif';"
			+ "var bcT = document.createElement('div'); bcT.textContent = title;"
			+ "bcT.style.cssText = 'color:#e8eaf0;font-size:15px;font-weight:600;margin-bottom:12px;max-width:88vw;overflow:hidden;text-overflow:ellipsis;white-space:nowrap';"
			+ "var bcVd = document.createElement('video'); bcVd.controls = true; bcVd.autoplay = true; bcVd.playsInline = true;"
			+ "bcVd.style.cssText = 'max-width:88vw;max-height:76vh;min-width:240px;border-radius:10px;background:#000;box-shadow:0 12px 40px rgba(0,0,0,0.6)';"
			+ "var bcH = document.createElement('div'); bcH.textContent = 'Click outside the video or press Esc to close';"
			+ "bcH.style.cssText = 'color:#8a90a0;font-size:12px;margin-top:12px';"
			+ "var bcX = document.createElement('div'); bcX.textContent = String.fromCharCode(215);"
			+ "bcX.style.cssText = 'position:absolute;top:12px;right:20px;color:#c8ccd8;font-size:30px;cursor:pointer;line-height:1';"
			+ "bcO.appendChild(bcT); bcO.appendChild(bcVd); bcO.appendChild(bcH); bcO.appendChild(bcX); document.body.appendChild(bcO);"
			+ "var bcU = null; bcV.playing = true;"
			+ "var bcKey = function(bcE) { bcE.stopImmediatePropagation();"
			+ " if (bcE.type === 'keydown' && (bcE.key === 'Escape' || bcE.keyCode === 27)) { bcE.preventDefault(); bcO.bcClose(); }"
			+ " else if (bcE.type === 'keydown' && bcE.key === ' ') { bcE.preventDefault(); if (bcVd.paused) bcVd.play(); else bcVd.pause(); } };"
			+ "window.addEventListener('keydown', bcKey, true); window.addEventListener('keyup', bcKey, true);"
			+ "bcO.bcClose = function() { try { bcVd.pause(); bcVd.removeAttribute('src'); bcVd.load(); } catch (bcE) {}"
			+ " if (bcO.parentNode) bcO.parentNode.removeChild(bcO); if (bcU) URL.revokeObjectURL(bcU);"
			+ " window.removeEventListener('keydown', bcKey, true); window.removeEventListener('keyup', bcKey, true); bcV.playing = false; };"
			+ "bcO.addEventListener('click', function(bcE) { if (bcE.target === bcO || bcE.target === bcX) bcO.bcClose(); });"
			// recorded webm has no length in it: jump to the end once so the browser works it out (the bar works then)
			+ "bcVd.addEventListener('loadedmetadata', function() { if (bcVd.duration === Infinity) { bcVd.currentTime = 1e101;"
			+ " var bcF = function() { bcVd.removeEventListener('timeupdate', bcF); bcVd.currentTime = 0; bcVd.play().catch(function() {}); };"
			+ " bcVd.addEventListener('timeupdate', bcF); } });"
			+ "bcVd.addEventListener('error', function() { bcH.textContent = 'This clip can\\'t be played any more (the relay keeps clips for a few hours)'; bcH.style.color = '#ef6b6b'; });"
			+ "if (id > 0) { bcV.get(id, function(bcC) { if (!bcC) { bcH.textContent = 'This clip was deleted'; return; } bcU = URL.createObjectURL(bcC.vid); bcVd.src = bcU; }); }"
			+ "else { var bcCk = window.__bcChat; if (!bcCk || !bcCk.mFetch) { bcVd.src = url; return; }"
			+ " bcH.textContent = 'Loading...';"
			+ " bcCk.mFetch(url).then(function(bcB) { if (!bcO.parentNode) return; bcH.textContent = 'Click outside the video or press Esc to close';"
			+ "  bcU = URL.createObjectURL(bcB); bcVd.src = bcU; })"
			+ " .catch(function() { bcH.textContent = 'This clip has expired on the relay: asked the sender to send it again. Try again when they are online';"
			+ "  bcH.style.color = '#f5b942'; bcCk.q.push(JSON.stringify({ k: 'gone', u: url })); }); }")
	public static native void bcVideoPlay(String url, String title, double id);

	/** True while the video player is open. */
	@JSBody(params = {}, script = BV_INIT + "return !!bcV.playing;")
	public static native boolean bcVideoOpen();

	@JSBody(params = {}, script = "var bcO = document.getElementById('bc-player'); if (bcO && bcO.bcClose) bcO.bcClose();")
	public static native void bcVideoClose();

	// ---- Borealis replays: recorded games (packets), gzipped in IndexedDB ---------------------

	private static final String BR_INIT = "var bcR = window.__bcRm || (window.__bcRm = { list: null, loading: false, ver: 1, ld: {}, chain: Promise.resolve() });"
			+ "if (!bcR.open) { bcR.open = function(bcCb) { if (bcR.db) { bcCb(bcR.db); return; } if (bcR.failed) { bcCb(null); return; }"
			+ "  try { var bcQ = indexedDB.open('borealis-replays', 1);"
			+ "   bcQ.onupgradeneeded = function() { var bcD = bcQ.result; bcD.createObjectStore('meta', { keyPath: 'id' }); bcD.createObjectStore('data', { keyPath: ['rid', 'seq'] }); };"
			+ "   bcQ.onsuccess = function() { bcR.db = bcQ.result; bcCb(bcR.db); };"
			+ "   bcQ.onerror = function() { bcR.failed = true; bcCb(null); }; } catch (bcE) { bcR.failed = true; bcCb(null); } };"
			// runs jobs one after another (appends must land before the replay is finished or loaded)
			+ " bcR.job = function(bcF) { bcR.chain = bcR.chain.then(function() { return new Promise(function(bcOk) { try { bcF(bcOk); } catch (bcE) { bcOk(); } }); }); };"
			+ " bcR.gz = function(bcU, bcCb) { if (!window.CompressionStream) { bcCb(new Blob([bcU]), false); return; }"
			+ "  new Response(new Blob([bcU]).stream().pipeThrough(new CompressionStream('gzip'))).blob().then(function(bcB) { bcCb(bcB, true); }, function() { bcCb(new Blob([bcU]), false); }); };"
			+ " bcR.ungz = function(bcRow) { if (!bcRow.z) return bcRow.b.arrayBuffer();"
			+ "  return new Response(bcRow.b.stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer(); };"
			+ " bcR.del = function(bcDb, bcId) { var bcTx = bcDb.transaction(['meta', 'data'], 'readwrite'); bcTx.objectStore('meta').delete(bcId);"
			+ "  bcTx.objectStore('data').delete(IDBKeyRange.bound([bcId, -Infinity], [bcId, Infinity])); return bcTx; }; }";

	/** Writes the replay's info (and so starts it in the list). */
	@JSBody(params = { "meta" }, script = BR_INIT
			+ "var bcM = JSON.parse(meta); bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; }"
			+ " var bcTx = bcDb.transaction('meta', 'readwrite'); bcTx.objectStore('meta').put(bcM);"
			+ " bcTx.oncomplete = function() { bcR.list = null; bcR.ver++; bcOk(); }; bcTx.onerror = function() { bcOk(); }; }); });")
	public static native void bcRmMeta(String meta);

	@JSBody(params = { "id", "seq", "data" }, script = BR_INIT
			+ "var bcU = new Uint8Array(data.length); bcU.set(data);"
			+ "bcR.job(function(bcOk) { bcR.gz(bcU, function(bcB, bcZ) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; }"
			+ " var bcTx = bcDb.transaction('data', 'readwrite'); bcTx.objectStore('data').put({ rid: id, seq: seq, b: bcB, z: bcZ });"
			+ " bcTx.oncomplete = function() { bcOk(); }; bcTx.onerror = function() { bcOk(); }; }); }); });")
	private static native void bcRmAppend0(double id, int seq, org.teavm.jso.typedarrays.Uint8Array data);

	/** Adds a piece of a recording (kept in order by seq). */
	public static void bcRmAppend(double id, int seq, byte[] data) {
		bcRmAppend0(id, seq, net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.unwrapUnsignedByteArray(data));
	}

	/** Deletes the oldest replays so only {@code keep} are left (the one being recorded is never deleted). */
	@JSBody(params = { "keep", "except" }, script = BR_INIT
			+ "bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; }"
			+ " var bcQ = bcDb.transaction('meta', 'readonly').objectStore('meta').getAllKeys();"
			+ " bcQ.onsuccess = function() { var bcK = bcQ.result.sort(function(a, b) { return b - a; }); var bcN = 0, bcTx = null;"
			+ "  for (var bcI = 0; bcI < bcK.length; bcI++) { if (bcK[bcI] === except) continue; bcN++; if (bcN > keep) bcTx = bcR.del(bcDb, bcK[bcI]); }"
			+ "  if (!bcTx) { bcOk(); return; } bcTx.oncomplete = function() { bcR.list = null; bcR.ver++; bcOk(); }; bcTx.onerror = function() { bcOk(); }; };"
			+ " bcQ.onerror = function() { bcOk(); }; }); });")
	public static native void bcRmPrune(int keep, double except);

	/** JSON list of replay infos, newest first, or null while it loads (call again). */
	@JSBody(params = {}, script = BR_INIT
			+ "if (bcR.failed) return '[]'; if (bcR.list) return bcR.list; if (bcR.loading) return null; bcR.loading = true;"
			+ "bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcR.list = '[]'; bcR.loading = false; bcOk(); return; }"
			+ " var bcQ = bcDb.transaction('meta', 'readonly').objectStore('meta').getAll();"
			+ " bcQ.onsuccess = function() { var bcL = bcQ.result || []; bcL.sort(function(a, b) { return b.id - a.id; }); bcR.list = JSON.stringify(bcL); bcR.loading = false; bcOk(); };"
			+ " bcQ.onerror = function() { bcR.list = '[]'; bcR.loading = false; bcOk(); }; }); });"
			+ "return null;")
	public static native String bcRmList();

	@JSBody(params = {}, script = BR_INIT + "return bcR.ver;")
	public static native int bcRmVersion();

	/** Starts loading a replay's packets; poll {@link #bcRmLoadState}. */
	@JSBody(params = { "id" }, script = BR_INIT
			+ "bcR.ld[id] = { s: 0 };"
			+ "bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcR.ld[id] = { s: -1 }; bcOk(); return; }"
			+ " var bcQ = bcDb.transaction('data', 'readonly').objectStore('data').getAll(IDBKeyRange.bound([id, 0], [id, Infinity]));"
			+ " bcQ.onsuccess = function() { var bcRows = bcQ.result || []; bcRows.sort(function(a, b) { return a.seq - b.seq; });"
			+ "  Promise.all(bcRows.map(bcR.ungz)).then(function(bcParts) { var bcN = 0; bcParts.forEach(function(bcP) { bcN += bcP.byteLength; });"
			+ "   var bcOut = new Uint8Array(bcN), bcAt = 0; bcParts.forEach(function(bcP) { bcOut.set(new Uint8Array(bcP), bcAt); bcAt += bcP.byteLength; });"
			+ "   bcR.ld[id] = { s: 1, d: bcOut }; bcOk(); }, function() { bcR.ld[id] = { s: -1 }; bcOk(); }); };"
			+ " bcQ.onerror = function() { bcR.ld[id] = { s: -1 }; bcOk(); }; }); });")
	public static native void bcRmLoad(double id);

	/** -1 failed, 0 loading, 1 ready, 2 not asked. */
	@JSBody(params = { "id" }, script = BR_INIT + "var bcF = bcR.ld[id]; return bcF ? bcF.s : 2;")
	public static native int bcRmLoadState(double id);

	@JSBody(params = { "id" }, script = BR_INIT + "var bcF = bcR.ld[id]; if (!bcF || bcF.s !== 1) return null; delete bcR.ld[id]; return bcF.d;")
	private static native org.teavm.jso.typedarrays.Uint8Array bcRmTake0(double id);

	public static byte[] bcRmTake(double id) {
		org.teavm.jso.typedarrays.Uint8Array a = bcRmTake0(id);
		return a == null ? null : net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.wrapUnsignedByteArray(a);
	}

	@JSBody(params = { "id" }, script = BR_INIT
			+ "bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; } var bcTx = bcR.del(bcDb, id);"
			+ " bcTx.oncomplete = function() { bcR.list = null; bcR.ver++; bcOk(); }; bcTx.onerror = function() { bcOk(); }; }); });")
	public static native void bcRmDelete(double id);

	/** Stores a replay's picture (a JPEG, as seq -1 in the data store). */
	@JSBody(params = { "id", "cvs" }, script = BR_INIT
			+ "try { var bcW = 320, bcH = 180, bcC = document.createElement('canvas'); bcC.width = bcW; bcC.height = bcH;"
			+ " var bcX = bcC.getContext('2d'), bcS = Math.max(bcW / cvs.width, bcH / cvs.height), bcDw = cvs.width * bcS, bcDh = cvs.height * bcS;"
			+ " bcX.drawImage(cvs, (bcW - bcDw) / 2, (bcH - bcDh) / 2, bcDw, bcDh);"
			+ " bcC.toBlob(function(bcB) { if (!bcB) return; bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; }"
			+ "  var bcTx = bcDb.transaction('data', 'readwrite'); bcTx.objectStore('data').put({ rid: id, seq: -1, b: bcB, z: false });"
			+ "  bcTx.oncomplete = function() { if (bcR.th) delete bcR.th[id]; bcR.thv = (bcR.thv || 0) + 1; bcOk(); }; bcTx.onerror = function() { bcOk(); }; }); }); },"
			+ " 'image/jpeg', 0.85); } catch (bcE) { }")
	public static native void bcRmThumbStore(double id, org.teavm.jso.dom.html.HTMLCanvasElement cvs);

	/** Starts loading a replay's picture; poll {@link #bcRmThumbState}. */
	@JSBody(params = { "id" }, script = BR_INIT
			+ "bcR.th = bcR.th || {}; if (bcR.th[id]) return; bcR.th[id] = { s: 0 };"
			+ "bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcR.th[id] = { s: -1 }; bcOk(); return; }"
			+ " var bcQ = bcDb.transaction('data', 'readonly').objectStore('data').get([id, -1]);"
			+ " bcQ.onsuccess = function() { var bcRow = bcQ.result; if (!bcRow) { bcR.th[id] = { s: -1 }; bcOk(); return; }"
			+ "  bcRow.b.arrayBuffer().then(function(bcA) { bcR.th[id] = { s: 1, d: new Uint8Array(bcA) }; bcOk(); }, function() { bcR.th[id] = { s: -1 }; bcOk(); }); };"
			+ " bcQ.onerror = function() { bcR.th[id] = { s: -1 }; bcOk(); }; }); });")
	public static native void bcRmThumbLoad(double id);

	/** -1 none, 0 loading, 1 ready, 2 not asked. */
	@JSBody(params = { "id" }, script = BR_INIT + "var bcF = bcR.th && bcR.th[id]; return bcF ? bcF.s : 2;")
	public static native int bcRmThumbState(double id);

	@JSBody(params = { "id" }, script = BR_INIT + "var bcF = bcR.th && bcR.th[id]; if (!bcF || bcF.s !== 1) return null; bcF.s = 3; var bcD = bcF.d; bcF.d = null; return bcD;")
	private static native org.teavm.jso.typedarrays.Uint8Array bcRmThumbTake0(double id);

	public static byte[] bcRmThumbTake(double id) {
		org.teavm.jso.typedarrays.Uint8Array a = bcRmThumbTake0(id);
		return a == null ? null : net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.wrapUnsignedByteArray(a);
	}

	/** Changes whenever a picture is stored (to reload the list's pictures). */
	@JSBody(params = {}, script = BR_INIT + "return bcR.thv || 0;")
	public static native int bcRmThumbVersion();

	/** Forgets loaded pictures (so they are read again). */
	@JSBody(params = {}, script = BR_INIT + "bcR.th = {};")
	public static native void bcRmThumbForget();

	@JSBody(params = { "meta", "data", "thumb" }, script = BR_INIT
			+ "var bcM = JSON.parse(meta), bcId = bcM.id, bcU = new Uint8Array(data.length); bcU.set(data);"
			+ "var bcT = null; if (thumb) { bcT = new Uint8Array(thumb.length); bcT.set(thumb); }"
			+ "var bcPieces = []; for (var bcI = 0; bcI < bcU.length; bcI += 262144) bcPieces.push(bcU.subarray(bcI, Math.min(bcU.length, bcI + 262144)));"
			+ "bcPieces.forEach(function(bcP, bcSeq) { bcR.job(function(bcOk) { bcR.gz(bcP, function(bcB, bcZ) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; }"
			+ " var bcTx = bcDb.transaction('data', 'readwrite'); bcTx.objectStore('data').put({ rid: bcId, seq: bcSeq, b: bcB, z: bcZ });"
			+ " bcTx.oncomplete = function() { bcOk(); }; bcTx.onerror = function() { bcOk(); }; }); }); }); });"
			+ "bcR.job(function(bcOk) { bcR.open(function(bcDb) { if (!bcDb) { bcOk(); return; }"
			+ " var bcTx = bcDb.transaction(['meta', 'data'], 'readwrite'); bcTx.objectStore('meta').put(bcM);"
			+ " if (bcT) bcTx.objectStore('data').put({ rid: bcId, seq: -1, b: new Blob([bcT], { type: 'image/jpeg' }), z: false });"
			+ " bcTx.oncomplete = function() { bcR.list = null; bcR.ver++; bcR.thv = (bcR.thv || 0) + 1; bcOk(); }; bcTx.onerror = function() { bcOk(); }; }); });")
	private static native void bcRmSaveNew0(String meta, org.teavm.jso.typedarrays.Uint8Array data, org.teavm.jso.typedarrays.Uint8Array thumb);

	/** Saves a whole new replay (the editor's results, imports): its info, packets and picture. */
	public static void bcRmSaveNew(String meta, byte[] data, byte[] thumb) {
		bcRmSaveNew0(meta, net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.unwrapUnsignedByteArray(data),
				thumb == null ? null : net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.unwrapUnsignedByteArray(thumb));
	}

	// ---- Borealis screenshot gallery (IndexedDB) ---------------------------------------------

	private static final String BS_INIT = "var bcG = window.__bcShots || (window.__bcShots = { list: null, loading: false, d: {}, ver: 1 });"
			+ "if (!bcG.open) bcG.open = function(bcCb) { if (bcG.db) { bcCb(bcG.db); return; }"
			+ " try { var bcR = indexedDB.open('borealis-screenshots', 1);"
			+ "  bcR.onupgradeneeded = function() { bcR.result.createObjectStore('shots', { keyPath: 'id' }); };"
			+ "  bcR.onsuccess = function() { bcG.db = bcR.result; bcCb(bcG.db); };"
			+ "  bcR.onerror = function() { bcG.failed = true; }; } catch (bcE) { bcG.failed = true; } };";

	@JSBody(params = { "cvs" }, script = BS_INIT
			+ "var bcId = Date.now(); var bcTw = 320, bcTh = Math.max(1, Math.round(320 * cvs.height / cvs.width));"
			+ "var bcT = document.createElement('canvas'); bcT.width = bcTw; bcT.height = bcTh;"
			+ "bcT.getContext('2d').drawImage(cvs, 0, 0, bcTw, bcTh);"
			+ "cvs.toBlob(function(bcB) { bcT.toBlob(function(bcTb) { bcG.open(function(bcDb) {"
			+ " var bcTx = bcDb.transaction('shots', 'readwrite');"
			+ " bcTx.objectStore('shots').put({ id: bcId, w: cvs.width, h: cvs.height, img: bcB, th: bcTb });"
			+ " bcTx.oncomplete = function() { bcG.list = null; bcG.ver++; }; }); }, 'image/jpeg', 0.8); }, 'image/jpeg', 0.92);")
	public static native void bcShotStore(org.teavm.jso.dom.html.HTMLCanvasElement cvs);

	/** JSON list [{id,w,h}] newest first, or null while it loads (call again). */
	@JSBody(params = {}, script = BS_INIT
			+ "if (bcG.failed) return '[]'; if (bcG.list) return bcG.list; if (bcG.loading) return null; bcG.loading = true;"
			+ "bcG.open(function(bcDb) { var bcOut = []; var bcQ = bcDb.transaction('shots', 'readonly').objectStore('shots').openCursor();"
			+ " bcQ.onsuccess = function() { var bcC = bcQ.result; if (bcC) { bcOut.push({ id: bcC.value.id, w: bcC.value.w, h: bcC.value.h }); bcC.continue(); }"
			+ "  else { bcOut.reverse(); bcG.list = JSON.stringify(bcOut); bcG.loading = false; } };"
			+ " bcQ.onerror = function() { bcG.list = '[]'; bcG.loading = false; }; });"
			+ "return null;")
	public static native String bcShotList();

	/** Changes whenever a screenshot is added or removed. */
	@JSBody(params = {}, script = BS_INIT + "return bcG.ver;")
	public static native int bcShotVersion();

	/** Starts loading a picture (thumb = small preview); poll {@link #bcShotState}. */
	@JSBody(params = { "id", "thumb" }, script = BS_INIT
			+ "var bcKey = id + (thumb ? 't' : 'f'); if (bcG.d[bcKey]) return; bcG.d[bcKey] = { s: 0 };"
			+ "bcG.open(function(bcDb) { var bcQ = bcDb.transaction('shots', 'readonly').objectStore('shots').get(id);"
			+ " bcQ.onsuccess = function() { var bcV = bcQ.result; var bcB = bcV ? (thumb ? bcV.th : bcV.img) : null;"
			+ "  if (!bcB) { bcG.d[bcKey] = { s: -1 }; return; }"
			+ "  bcB.arrayBuffer().then(function(bcA) { bcG.d[bcKey] = { s: 1, d: new Uint8Array(bcA) }; }, function() { bcG.d[bcKey] = { s: -1 }; }); };"
			+ " bcQ.onerror = function() { bcG.d[bcKey] = { s: -1 }; }; });")
	public static native void bcShotLoad(double id, boolean thumb);

	/** -1 failed, 0 loading, 1 ready, 2 not asked. */
	@JSBody(params = { "id", "thumb" }, script = BS_INIT + "var bcF = bcG.d[id + (thumb ? 't' : 'f')]; return bcF ? bcF.s : 2;")
	public static native int bcShotState(double id, boolean thumb);

	@JSBody(params = { "id", "thumb" }, script = BS_INIT
			+ "var bcKey = id + (thumb ? 't' : 'f'); var bcF = bcG.d[bcKey]; if (!bcF || bcF.s !== 1) return null; delete bcG.d[bcKey]; return bcF.d;")
	private static native org.teavm.jso.typedarrays.Uint8Array bcShotTake0(double id, boolean thumb);

	public static byte[] bcShotTake(double id, boolean thumb) {
		org.teavm.jso.typedarrays.Uint8Array a = bcShotTake0(id, thumb);
		return a == null ? null : net.lax1dude.eaglercraft.internal.teavm.TeaVMUtils.wrapUnsignedByteArray(a);
	}

	@JSBody(params = { "id" }, script = BS_INIT
			+ "bcG.open(function(bcDb) { var bcTx = bcDb.transaction('shots', 'readwrite'); bcTx.objectStore('shots').delete(id);"
			+ " bcTx.oncomplete = function() { bcG.list = null; bcG.ver++; }; });")
	public static native void bcShotDelete(double id);

	@JSBody(params = { "id", "name" }, script = BS_INIT
			+ "bcG.open(function(bcDb) { var bcQ = bcDb.transaction('shots', 'readonly').objectStore('shots').get(id);"
			+ " bcQ.onsuccess = function() { if (!bcQ.result) return; var bcU = URL.createObjectURL(bcQ.result.img);"
			+ "  var bcA = document.createElement('a'); bcA.href = bcU; bcA.download = name; bcA.style.display = 'none';"
			+ "  document.body.appendChild(bcA); bcA.click(); setTimeout(function() { document.body.removeChild(bcA); URL.revokeObjectURL(bcU); }, 1000); }; });")
	public static native void bcShotDownload(double id, String name);

}