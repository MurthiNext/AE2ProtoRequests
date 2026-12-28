package com.murthinext.ae2pr.third_party.jsvg;

import java.awt.Color;
import java.awt.MultipleGradientPaint;
import java.awt.geom.AffineTransform;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

final class SvgParser {

    private static final float DEFAULT_WIDTH = 300.0F;
    private static final float DEFAULT_HEIGHT = 150.0F;

    private final Map<String, GradientServer> gradients = new HashMap<>();
    private final Map<String, GaussianBlurFilter> filters = new HashMap<>();
    private boolean hasAnimations;
    private long animationEndMillis;

    private SvgParser() {}

    static SvgDocument parse(InputStream stream) throws IOException {
        XmlElement rootElement = readXml(stream);
        if (rootElement == null || !"svg".equals(rootElement.tag)) {
            throw new IOException("Root element is not <svg>");
        }
        SvgParser parser = new SvgParser();
        parser.collectDefinitions(rootElement);
        for (GradientServer gradient : parser.gradients.values()) {
            gradient.resolveTemplates(parser.gradients);
        }

        ViewBox viewBox = ViewBox.parse(rootElement.attrs.get("viewbox"));
        Length widthAttr = Length.parse(rootElement.attrs.get("width"), Length.UNSPECIFIED);
        Length heightAttr = Length.parse(rootElement.attrs.get("height"), Length.UNSPECIFIED);

        float intrinsicW;
        float intrinsicH;
        if (widthAttr.isSpecified() && !widthAttr.isPercent() && heightAttr.isSpecified() && !heightAttr.isPercent()) {
            intrinsicW = widthAttr.resolve(DEFAULT_WIDTH, DEFAULT_HEIGHT, Length.Axis.WIDTH);
            intrinsicH = heightAttr.resolve(DEFAULT_WIDTH, DEFAULT_HEIGHT, Length.Axis.HEIGHT);
        } else if (viewBox != null) {
            if (widthAttr.isSpecified() && !widthAttr.isPercent()) {
                intrinsicW = widthAttr.resolve(viewBox.width, viewBox.height, Length.Axis.WIDTH);
                intrinsicH = intrinsicW * (viewBox.height / viewBox.width);
            } else if (heightAttr.isSpecified() && !heightAttr.isPercent()) {
                intrinsicH = heightAttr.resolve(viewBox.width, viewBox.height, Length.Axis.HEIGHT);
                intrinsicW = intrinsicH * (viewBox.width / viewBox.height);
            } else {
                intrinsicW = viewBox.width;
                intrinsicH = viewBox.height;
            }
        } else {
            intrinsicW = widthAttr.isSpecified()
                    ? widthAttr.resolve(DEFAULT_WIDTH, DEFAULT_HEIGHT, Length.Axis.WIDTH)
                    : DEFAULT_WIDTH;
            intrinsicH = heightAttr.isSpecified()
                    ? heightAttr.resolve(DEFAULT_WIDTH, DEFAULT_HEIGHT, Length.Axis.HEIGHT)
                    : DEFAULT_HEIGHT;
        }

        if (viewBox == null) {
            viewBox = new ViewBox(0.0F, 0.0F, intrinsicW, intrinsicH);
        }

        GroupNode rootNode = parser.buildGroup(rootElement);
        return new SvgDocument(
                rootNode,
                intrinsicW,
                intrinsicH,
                viewBox,
                rootElement.attrs.get("preserveaspectratio"),
                parser.gradients,
                parser.filters,
                parser.hasAnimations,
                parser.animationEndMillis);
    }

    private void collectDefinitions(XmlElement element) {
        if ("lineargradient".equals(element.tag) || "radialgradient".equals(element.tag)) {
            String id = element.attrs.get("id");
            if (id != null && !id.isBlank()) {
                gradients.put(id.trim(), buildGradient(element));
            }
            return;
        }
        if ("filter".equals(element.tag)) {
            String id = element.attrs.get("id");
            if (id != null && !id.isBlank()) {
                filters.put(id.trim(), buildFilter(element));
            }
            return;
        }
        for (XmlElement child : element.children) {
            collectDefinitions(child);
        }
    }

    private GradientServer buildGradient(XmlElement element) {
        Map<String, String> attrs = element.attrs;
        boolean linear = "lineargradient".equals(element.tag);
        String href = attrs.get("href");
        String templateId =
                (href != null && href.trim().startsWith("#")) ? href.trim().substring(1) : null;

        String unitsAttr = attrs.get("gradientunits");
        Boolean obb = null;
        if (unitsAttr != null) {
            String trimmed = unitsAttr.trim();
            if ("userSpaceOnUse".equalsIgnoreCase(trimmed)) {
                obb = Boolean.FALSE;
            } else if ("objectBoundingBox".equalsIgnoreCase(trimmed)) {
                obb = Boolean.TRUE;
            }
        }

        String spreadAttr = attrs.get("spreadmethod");
        MultipleGradientPaint.CycleMethod cycle = null;
        if (spreadAttr != null) {
            cycle = switch (spreadAttr.trim().toLowerCase(Locale.ROOT)) {
                case "reflect" -> MultipleGradientPaint.CycleMethod.REFLECT;
                case "repeat" -> MultipleGradientPaint.CycleMethod.REPEAT;
                case "pad" -> MultipleGradientPaint.CycleMethod.NO_CYCLE;
                default -> null;
            };
        }

        AffineTransform gt = TransformParser.parse(attrs.get("gradienttransform"));
        List<GradientServer.Stop> stops = new ArrayList<>();
        for (XmlElement child : element.children) {
            if ("stop".equals(child.tag)) {
                float offset = NumberParser.parsePercentageOrFraction(child.attrs.get("offset"), 0.0F);
                Color color = ColorParser.parseColor(child.attrs.get("stop-color"), Color.BLACK);
                float stopOpacity = NumberParser.parsePercentageOrFraction(child.attrs.get("stop-opacity"), 1.0F);
                stops.add(new GradientServer.Stop(offset, ColorParser.withAlpha(color, stopOpacity)));
            }
        }

        GradientServer server = new GradientServer(
                linear ? GradientServer.Type.LINEAR : GradientServer.Type.RADIAL, templateId, obb, cycle, gt, stops);
        if (linear) {
            server.setLinearCoords(
                    parseNullableLength(attrs.get("x1")),
                    parseNullableLength(attrs.get("y1")),
                    parseNullableLength(attrs.get("x2")),
                    parseNullableLength(attrs.get("y2")));
        } else {
            server.setRadialCoords(
                    parseNullableLength(attrs.get("cx")),
                    parseNullableLength(attrs.get("cy")),
                    parseNullableLength(attrs.get("r")),
                    parseNullableLength(attrs.get("fx")),
                    parseNullableLength(attrs.get("fy")));
        }
        return server;
    }

    private GaussianBlurFilter buildFilter(XmlElement element) {
        Map<String, String> attrs = element.attrs;
        String filterUnits = attrs.get("filterunits");
        boolean filterObb = filterUnits == null || !"userSpaceOnUse".equalsIgnoreCase(filterUnits.trim());

        String primUnits = attrs.get("primitiveunits");
        boolean primObb = primUnits != null && "objectBoundingBox".equalsIgnoreCase(primUnits.trim());

        Length x = Length.parse(attrs.get("x"), Length.ofPercent(-10.0F));
        Length y = Length.parse(attrs.get("y"), Length.ofPercent(-10.0F));
        Length width = Length.parse(attrs.get("width"), Length.ofPercent(120.0F));
        Length height = Length.parse(attrs.get("height"), Length.ofPercent(120.0F));

        List<GaussianBlurFilter.BlurStep> steps = new ArrayList<>();
        for (XmlElement child : element.children) {
            if ("fegaussianblur".equals(child.tag)) {
                float[] std = NumberParser.parseFloatList(child.attrs.get("stddeviation"));
                float sx = std.length >= 1 ? Math.max(0.0F, std[0]) : 0.0F;
                float sy = std.length >= 2 ? Math.max(0.0F, std[1]) : sx;

                String edgeAttr = child.attrs.get("edgemode");
                GaussianBlurFilter.EdgeMode edgeMode = GaussianBlurFilter.EdgeMode.DUPLICATE;
                if (edgeAttr != null) {
                    edgeMode = switch (edgeAttr.trim().toLowerCase(Locale.ROOT)) {
                        case "wrap" -> GaussianBlurFilter.EdgeMode.WRAP;
                        case "none" -> GaussianBlurFilter.EdgeMode.NONE;
                        default -> GaussianBlurFilter.EdgeMode.DUPLICATE;
                    };
                }

                String inAttr = child.attrs.get("in");
                boolean sourceAlpha = inAttr != null && "SourceAlpha".equalsIgnoreCase(inAttr.trim());
                steps.add(new GaussianBlurFilter.BlurStep(sx, sy, edgeMode, sourceAlpha));
            }
        }
        return new GaussianBlurFilter(x, y, width, height, filterObb, primObb, steps);
    }

    private GroupNode buildGroup(XmlElement element) {
        Map<String, String> attrs = element.attrs;
        SvgStyle style = SvgStyle.parse(attrs);
        AffineTransform transform = TransformParser.parse(attrs.get("transform"));
        String filterId = NumberParser.parseUrlRef(attrs.get("filter"));
        float opacity = SvgStyle.clamp01(NumberParser.parsePercentageOrFraction(attrs.get("opacity"), 1.0F));
        boolean displayNone = isDisplayNone(attrs);
        List<AnimationTrack> animations = parseAnimations(element);

        List<SvgNode> children = new ArrayList<>();
        for (XmlElement child : element.children) {
            SvgNode node = buildNode(child);
            if (node != null) {
                children.add(node);
            }
        }
        return new GroupNode(style, transform, filterId, opacity, displayNone, animations, children);
    }

    private SvgNode buildNode(XmlElement element) {
        return switch (element.tag) {
            case "g", "svg" -> buildGroup(element);
            case "path", "rect", "circle", "ellipse", "line", "polyline", "polygon" -> buildShape(element);
            default -> null;
        };
    }

    private ShapeNode buildShape(XmlElement element) {
        Map<String, String> attrs = element.attrs;
        SvgStyle style = SvgStyle.parse(attrs);
        AffineTransform transform = TransformParser.parse(attrs.get("transform"));
        String filterId = NumberParser.parseUrlRef(attrs.get("filter"));
        float opacity = SvgStyle.clamp01(NumberParser.parsePercentageOrFraction(attrs.get("opacity"), 1.0F));
        boolean displayNone = isDisplayNone(attrs);
        List<AnimationTrack> animations = parseAnimations(element);
        float pathLength = NumberParser.parseFloat(attrs.get("pathlength"), -1.0F);

        return switch (element.tag) {
            case "path" ->
                ShapeNode.path(
                        style, transform, filterId, opacity, displayNone, animations, attrs.get("d"), pathLength);
            case "rect" ->
                ShapeNode.dynamic(
                        style,
                        transform,
                        filterId,
                        opacity,
                        displayNone,
                        animations,
                        ShapeNode.KIND_RECT,
                        new Length[] {
                            Length.parse(attrs.get("x"), Length.ZERO),
                            Length.parse(attrs.get("y"), Length.ZERO),
                            Length.parse(attrs.get("width"), Length.ZERO),
                            Length.parse(attrs.get("height"), Length.ZERO),
                            Length.parse(attrs.get("rx"), Length.UNSPECIFIED),
                            Length.parse(attrs.get("ry"), Length.UNSPECIFIED)
                        },
                        true,
                        pathLength);
            case "circle" ->
                ShapeNode.dynamic(
                        style,
                        transform,
                        filterId,
                        opacity,
                        displayNone,
                        animations,
                        ShapeNode.KIND_CIRCLE,
                        new Length[] {
                            Length.parse(attrs.get("cx"), Length.ZERO),
                            Length.parse(attrs.get("cy"), Length.ZERO),
                            Length.parse(attrs.get("r"), Length.ZERO)
                        },
                        true,
                        pathLength);
            case "ellipse" ->
                ShapeNode.dynamic(
                        style,
                        transform,
                        filterId,
                        opacity,
                        displayNone,
                        animations,
                        ShapeNode.KIND_ELLIPSE,
                        new Length[] {
                            Length.parse(attrs.get("cx"), Length.ZERO),
                            Length.parse(attrs.get("cy"), Length.ZERO),
                            Length.parse(attrs.get("rx"), Length.ZERO),
                            Length.parse(attrs.get("ry"), Length.ZERO)
                        },
                        true,
                        pathLength);
            case "line" ->
                ShapeNode.dynamic(
                        style,
                        transform,
                        filterId,
                        opacity,
                        displayNone,
                        animations,
                        ShapeNode.KIND_LINE,
                        new Length[] {
                            Length.parse(attrs.get("x1"), Length.ZERO),
                            Length.parse(attrs.get("y1"), Length.ZERO),
                            Length.parse(attrs.get("x2"), Length.ZERO),
                            Length.parse(attrs.get("y2"), Length.ZERO)
                        },
                        false,
                        pathLength);
            case "polyline" ->
                ShapeNode.poly(
                        style,
                        transform,
                        filterId,
                        opacity,
                        displayNone,
                        animations,
                        NumberParser.parseFloatList(attrs.get("points")),
                        false,
                        pathLength);
            case "polygon" ->
                ShapeNode.poly(
                        style,
                        transform,
                        filterId,
                        opacity,
                        displayNone,
                        animations,
                        NumberParser.parseFloatList(attrs.get("points")),
                        true,
                        pathLength);
            default -> null;
        };
    }

    private List<AnimationTrack> parseAnimations(XmlElement element) {
        List<AnimationTrack> tracks = null;
        for (XmlElement child : element.children) {
            boolean isAnimate = "animate".equals(child.tag);
            boolean isSet = "set".equals(child.tag);
            if (!isAnimate && !isSet) {
                continue;
            }
            Map<String, String> a = child.attrs;
            AnimationTrack track = AnimationTrack.parse(
                    isSet,
                    a.get("attributename"),
                    a.get("values"),
                    a.get("from"),
                    a.get("to"),
                    a.get("by"),
                    a.get("keytimes"),
                    a.get("begin"),
                    a.get("dur"),
                    a.get("repeatcount"),
                    a.get("fill"),
                    a.get("additive"));
            if (track != null) {
                if (tracks == null) {
                    tracks = new ArrayList<>(2);
                }
                tracks.add(track);
                hasAnimations = true;
                long end = track.endTimeMillis();
                if (end > animationEndMillis) {
                    animationEndMillis = end;
                }
            }
        }
        return tracks != null ? tracks : Collections.emptyList();
    }

    private static Length parseNullableLength(String text) {
        Length length = Length.parse(text, Length.UNSPECIFIED);
        return length.isSpecified() ? length : null;
    }

    private static boolean isDisplayNone(Map<String, String> attrs) {
        String display = attrs.get("display");
        return display != null && "none".equalsIgnoreCase(display.trim());
    }

    private static XmlElement readXml(InputStream stream) throws IOException {
        XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, Boolean.FALSE);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, Boolean.FALSE);
        factory.setProperty(XMLInputFactory.IS_REPLACING_ENTITY_REFERENCES, Boolean.FALSE);

        XMLStreamReader reader = null;
        try {
            reader = factory.createXMLStreamReader(stream);
            Deque<XmlElement> stack = new ArrayDeque<>();
            XmlElement root = null;
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    String tag = reader.getLocalName().toLowerCase(Locale.ROOT);
                    Map<String, String> attrs = readAttributes(reader);
                    XmlElement elem = new XmlElement(tag, attrs);
                    if (stack.isEmpty()) {
                        root = elem;
                    } else {
                        stack.peek().children.add(elem);
                    }
                    stack.push(elem);
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    if (!stack.isEmpty()) {
                        stack.pop();
                    }
                }
            }
            return root;
        } catch (XMLStreamException exception) {
            throw new IOException("Failed to parse SVG XML", exception);
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (XMLStreamException ignored) {
                }
            }
        }
    }

    private static Map<String, String> readAttributes(XMLStreamReader reader) {
        int count = reader.getAttributeCount();
        if (count == 0) {
            return Collections.emptyMap();
        }
        Map<String, String> attrs = new HashMap<>(count + 2);
        String inlineStyle = null;
        for (int i = 0; i < count; i++) {
            String name = reader.getAttributeLocalName(i).toLowerCase(Locale.ROOT);
            String value = reader.getAttributeValue(i);
            if ("style".equals(name)) {
                inlineStyle = value;
            } else {
                attrs.put(name, value);
            }
        }
        if (inlineStyle != null && !inlineStyle.isBlank()) {
            String[] declarations = inlineStyle.split(";");
            for (String decl : declarations) {
                int colon = decl.indexOf(':');
                if (colon > 0 && colon < decl.length() - 1) {
                    String key = decl.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                    String val = decl.substring(colon + 1).trim();
                    if (!key.isEmpty() && !val.isEmpty()) {
                        attrs.put(key, val);
                    }
                }
            }
        }
        return attrs;
    }

    private static final class XmlElement {
        final String tag;
        final Map<String, String> attrs;
        final List<XmlElement> children = new ArrayList<>();

        XmlElement(String tag, Map<String, String> attrs) {
            this.tag = tag;
            this.attrs = attrs;
        }
    }
}
