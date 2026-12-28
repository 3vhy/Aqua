package dev.aqua.client.render;

import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Aqua's original outline icon set, described as Java2D vector paths on a 24x24 grid and
 * rasterised per pixel size by {@link IconAtlas}.
 */
public enum Icon {
    MORE {
        void draw(Graphics2D g) {
            for (int i = 0; i < 3; i++) {
                g.fill(new Ellipse2D.Double(3.6 + i * 6.4, 10, 4, 4));
            }
        }
    },
    SHARE {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(12, 3.5, 12, 14.5));
            Path2D p = new Path2D.Double();
            p.moveTo(8, 7.4);
            p.lineTo(12, 3.4);
            p.lineTo(16, 7.4);
            g.draw(p);
            p = new Path2D.Double();
            p.moveTo(5, 12);
            p.lineTo(5, 20);
            p.lineTo(19, 20);
            p.lineTo(19, 12);
            g.draw(p);
        }
    },
    HEADING {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 3);
            p.lineTo(19, 20);
            p.lineTo(12, 16.4);
            p.lineTo(5, 20);
            p.closePath();
            g.fill(p);
        }
    },
    SHUFFLE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(3, 7);
            p.lineTo(7, 7);
            p.curveTo(12, 7, 11, 17, 16, 17);
            p.lineTo(20, 17);
            g.draw(p);
            p = new Path2D.Double();
            p.moveTo(3, 17);
            p.lineTo(7, 17);
            p.curveTo(12, 17, 11, 7, 16, 7);
            p.lineTo(20, 7);
            g.draw(p);
            arrowHead(g, 21, 7, 1, 0);
            arrowHead(g, 21, 17, 1, 0);
        }
    },
    REPEAT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(3.5, 11);
            p.lineTo(3.5, 10);
            p.curveTo(3.5, 7.5, 5, 6.5, 7, 6.5);
            p.lineTo(20, 6.5);
            g.draw(p);
            arrowHead(g, 20.5, 6.5, 1, 0);
            p = new Path2D.Double();
            p.moveTo(20.5, 13);
            p.lineTo(20.5, 14);
            p.curveTo(20.5, 16.5, 19, 17.5, 17, 17.5);
            p.lineTo(4, 17.5);
            g.draw(p);
            arrowHead(g, 3.5, 17.5, -1, 0);
        }
    },
    CHECK_ROUND {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            Path2D p = new Path2D.Double();
            p.moveTo(8, 12.4);
            p.lineTo(11, 15.2);
            p.lineTo(16.2, 9.4);
            g.draw(p);
        }
    },
    DROP {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 2.5);
            p.curveTo(12, 2.5, 5, 10, 5, 14.5);
            p.curveTo(5, 18.5, 8.2, 21.5, 12, 21.5);
            p.curveTo(15.8, 21.5, 19, 18.5, 19, 14.5);
            p.curveTo(19, 10, 12, 2.5, 12, 2.5);
            p.closePath();
            g.fill(p);
        }
    },
    USER {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(8, 3.5, 8, 8));
            g.draw(new Arc2D.Double(4.5, 13.5, 15, 13, 0, 180, Arc2D.OPEN));
        }
    },
    MEMORY {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(3, 7, 18, 10, 3, 3));
            for (int i = 0; i < 3; i++) {
                g.draw(new Line2D.Double(7.5 + i * 4.5, 17, 7.5 + i * 4.5, 20));
            }
            g.draw(new Line2D.Double(7, 11, 7, 13));
            g.draw(new Line2D.Double(10.5, 11, 10.5, 13));
            g.draw(new Line2D.Double(13.5, 11, 13.5, 13));
            g.draw(new Line2D.Double(17, 11, 17, 13));
        }
    },
    GLOBE {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            g.draw(new Ellipse2D.Double(8, 3, 8, 18));
            g.draw(new Line2D.Double(3.5, 12, 20.5, 12));
        }
    },
    WIFI {
        void draw(Graphics2D g) {
            for (int i = 1; i <= 3; i++) {
                double r = 4.5 * i;
                g.draw(new Arc2D.Double(12 - r, 19 - r, r * 2, r * 2, 45, 90, Arc2D.OPEN));
            }
            g.fill(new Ellipse2D.Double(10.5, 17.5, 3, 3));
        }
    },
    COMMAND {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(9, 9);
            p.lineTo(15, 9);
            p.lineTo(15, 15);
            p.lineTo(9, 15);
            p.closePath();
            g.draw(p);
            g.draw(new Arc2D.Double(3.5, 3.5, 5.5, 5.5, -90, 270, Arc2D.OPEN));
            g.draw(new Arc2D.Double(15, 3.5, 5.5, 5.5, 180, -270, Arc2D.OPEN));
            g.draw(new Arc2D.Double(3.5, 15, 5.5, 5.5, 90, -270, Arc2D.OPEN));
            g.draw(new Arc2D.Double(15, 15, 5.5, 5.5, 90, 270, Arc2D.OPEN));
        }
    },
    FLASK {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(10, 3.5);
            p.lineTo(10, 9.5);
            p.lineTo(4.8, 18.6);
            p.curveTo(4.2, 19.7, 5, 21, 6.3, 21);
            p.lineTo(17.7, 21);
            p.curveTo(19, 21, 19.8, 19.7, 19.2, 18.6);
            p.lineTo(14, 9.5);
            p.lineTo(14, 3.5);
            g.draw(p);
            g.draw(new Line2D.Double(8.5, 3.5, 15.5, 3.5));
            g.draw(new Line2D.Double(7.2, 15, 16.8, 15));
        }
    },
    DISC {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            g.draw(new Ellipse2D.Double(9.5, 9.5, 5, 5));
        }
    },
    NOTE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(9, 18);
            p.lineTo(9, 5.5);
            p.lineTo(19, 3.5);
            p.lineTo(19, 16);
            g.draw(p);
            g.draw(new Ellipse2D.Double(3.5, 15.5, 5.5, 5));
            g.draw(new Ellipse2D.Double(13.5, 13.5, 5.5, 5));
        }
    },
    CLOCK {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            Path2D p = new Path2D.Double();
            p.moveTo(12, 7);
            p.lineTo(12, 12);
            p.lineTo(15.5, 14);
            g.draw(p);
        }
    },
    COMPASS {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            Path2D p = new Path2D.Double();
            p.moveTo(15.5, 8.5);
            p.lineTo(13.5, 13.5);
            p.lineTo(8.5, 15.5);
            p.lineTo(10.5, 10.5);
            p.closePath();
            g.fill(p);
        }
    },
    SHIELD {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 2.8);
            p.lineTo(19.5, 5.8);
            p.curveTo(19.5, 13, 16.5, 18.5, 12, 21.2);
            p.curveTo(7.5, 18.5, 4.5, 13, 4.5, 5.8);
            p.closePath();
            g.draw(p);
        }
    },
    GAUGE {
        void draw(Graphics2D g) {
            g.draw(new Arc2D.Double(3, 5, 18, 18, -20, 220, Arc2D.OPEN));
            g.draw(new Line2D.Double(12, 14, 16, 9.5));
            g.fill(new Ellipse2D.Double(10.5, 12.5, 3, 3));
        }
    },
    MOUSE {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(6.5, 3, 11, 18, 10, 10));
            g.draw(new Line2D.Double(12, 6.5, 12, 10));
        }
    },
    KEYBOARD {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(2.5, 6, 19, 12, 4, 4));
            for (int i = 0; i < 4; i++) {
                g.fill(new Ellipse2D.Double(5.6 + i * 3.6, 9.2, 1.8, 1.8));
            }
            g.draw(new Line2D.Double(8, 14.5, 16, 14.5));
        }
    },
    BOX {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 3);
            p.lineTo(20, 7.5);
            p.lineTo(20, 16.5);
            p.lineTo(12, 21);
            p.lineTo(4, 16.5);
            p.lineTo(4, 7.5);
            p.closePath();
            g.draw(p);
            Path2D q = new Path2D.Double();
            q.moveTo(4.3, 7.7);
            q.lineTo(12, 12);
            q.lineTo(19.7, 7.7);
            q.moveTo(12, 12);
            q.lineTo(12, 20.7);
            g.draw(q);
        }
    },
    BOLT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(13.5, 2.5);
            p.lineTo(5, 13.5);
            p.lineTo(11.5, 13.5);
            p.lineTo(10.5, 21.5);
            p.lineTo(19, 10.5);
            p.lineTo(12.5, 10.5);
            p.closePath();
            g.draw(p);
        }
    },
    EYE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(2.5, 12);
            p.curveTo(5.5, 6.5, 9, 5, 12, 5);
            p.curveTo(15, 5, 18.5, 6.5, 21.5, 12);
            p.curveTo(18.5, 17.5, 15, 19, 12, 19);
            p.curveTo(9, 19, 5.5, 17.5, 2.5, 12);
            p.closePath();
            g.draw(p);
            g.draw(new Ellipse2D.Double(9, 9, 6, 6));
        }
    },
    SEARCH {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(4, 4, 12.5, 12.5));
            g.draw(new Line2D.Double(14.8, 14.8, 20, 20));
        }
    },
    CHEVRON_RIGHT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(9.5, 6);
            p.lineTo(15.5, 12);
            p.lineTo(9.5, 18);
            g.draw(p);
        }
    },
    CHEVRON_DOWN {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(6, 9.5);
            p.lineTo(12, 15.5);
            p.lineTo(18, 9.5);
            g.draw(p);
        }
    },
    CHEVRON_LEFT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(14.5, 6);
            p.lineTo(8.5, 12);
            p.lineTo(14.5, 18);
            g.draw(p);
        }
    },
    CLOSE {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(6, 6, 18, 18));
            g.draw(new Line2D.Double(18, 6, 6, 18));
        }
    },
    CHECK {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(5, 12.5);
            p.lineTo(10, 17.5);
            p.lineTo(19, 7);
            g.draw(p);
        }
    },
    PLUS {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(12, 5, 12, 19));
            g.draw(new Line2D.Double(5, 12, 19, 12));
        }
    },
    TRASH {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(4, 6.5, 20, 6.5));
            Path2D p = new Path2D.Double();
            p.moveTo(9, 6.5);
            p.lineTo(9, 3.5);
            p.lineTo(15, 3.5);
            p.lineTo(15, 6.5);
            g.draw(p);
            Path2D b = new Path2D.Double();
            b.moveTo(6, 6.5);
            b.lineTo(7, 20.5);
            b.lineTo(17, 20.5);
            b.lineTo(18, 6.5);
            g.draw(b);
        }
    },
    COPY {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(8.5, 8.5, 12, 12, 3, 3));
            Path2D p = new Path2D.Double();
            p.moveTo(15.5, 8.5);
            p.lineTo(15.5, 5.5);
            p.quadTo(15.5, 3.5, 13.5, 3.5);
            p.lineTo(5.5, 3.5);
            p.quadTo(3.5, 3.5, 3.5, 5.5);
            p.lineTo(3.5, 13.5);
            p.quadTo(3.5, 15.5, 5.5, 15.5);
            p.lineTo(8.5, 15.5);
            g.draw(p);
        }
    },
    IMPORT {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(12, 3.5, 12, 15));
            Path2D p = new Path2D.Double();
            p.moveTo(7.5, 10.5);
            p.lineTo(12, 15);
            p.lineTo(16.5, 10.5);
            g.draw(p);
            Path2D t = new Path2D.Double();
            t.moveTo(4, 15.5);
            t.lineTo(4, 20);
            t.lineTo(20, 20);
            t.lineTo(20, 15.5);
            g.draw(t);
        }
    },
    EXPORT {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(12, 15, 12, 3.5));
            Path2D p = new Path2D.Double();
            p.moveTo(7.5, 8);
            p.lineTo(12, 3.5);
            p.lineTo(16.5, 8);
            g.draw(p);
            Path2D t = new Path2D.Double();
            t.moveTo(4, 15.5);
            t.lineTo(4, 20);
            t.lineTo(20, 20);
            t.lineTo(20, 15.5);
            g.draw(t);
        }
    },
    EDIT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(15.5, 4.5);
            p.lineTo(19.5, 8.5);
            p.lineTo(8.5, 19.5);
            p.lineTo(4, 20);
            p.lineTo(4.5, 15.5);
            p.closePath();
            g.draw(p);
        }
    },
    RESET {
        void draw(Graphics2D g) {
            g.draw(new Arc2D.Double(4, 4, 16, 16, 100, 290, Arc2D.OPEN));
            Path2D p = new Path2D.Double();
            p.moveTo(5.5, 3.5);
            p.lineTo(5.5, 8.5);
            p.lineTo(10.5, 8.5);
            g.draw(p);
        }
    },
    MONITOR {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(3, 4, 18, 12.5, 3, 3));
            g.draw(new Line2D.Double(12, 16.5, 12, 20));
            g.draw(new Line2D.Double(8, 20.5, 16, 20.5));
        }
    },
    LAYOUT {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(3, 4, 18, 16, 4, 4));
            g.draw(new Line2D.Double(3, 9.5, 21, 9.5));
            g.draw(new Line2D.Double(9.5, 9.5, 9.5, 20));
        }
    },
    PALETTE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 3);
            p.curveTo(6.5, 3, 3, 7, 3, 12);
            p.curveTo(3, 17, 7, 21, 12, 21);
            p.curveTo(13.5, 21, 14, 19.8, 13.2, 18.6);
            p.curveTo(12.4, 17.4, 13.2, 15.8, 14.8, 15.8);
            p.lineTo(17, 15.8);
            p.curveTo(19.4, 15.8, 21, 14, 21, 11.5);
            p.curveTo(21, 6.8, 17, 3, 12, 3);
            p.closePath();
            g.draw(p);
            g.fill(new Ellipse2D.Double(6.6, 10.2, 2.4, 2.4));
            g.fill(new Ellipse2D.Double(9.6, 6.2, 2.4, 2.4));
            g.fill(new Ellipse2D.Double(14.2, 6.6, 2.4, 2.4));
        }
    },
    FOLDER {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(3, 7);
            p.quadTo(3, 5, 5, 5);
            p.lineTo(9.5, 5);
            p.lineTo(11.5, 7.5);
            p.lineTo(19, 7.5);
            p.quadTo(21, 7.5, 21, 9.5);
            p.lineTo(21, 17);
            p.quadTo(21, 19, 19, 19);
            p.lineTo(5, 19);
            p.quadTo(3, 19, 3, 17);
            p.closePath();
            g.draw(p);
        }
    },
    GEAR {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(9, 9, 6, 6));
            Path2D p = new Path2D.Double();
            int teeth = 8;
            for (int i = 0; i < teeth * 2; i++) {
                double a = Math.PI * 2 * i / (teeth * 2);
                double a2 = Math.PI * 2 * (i + 1) / (teeth * 2);
                double r = (i % 2 == 0) ? 8.6 : 6.6;
                double x1 = 12 + Math.cos(a) * r, y1 = 12 + Math.sin(a) * r;
                double x2 = 12 + Math.cos(a2) * r, y2 = 12 + Math.sin(a2) * r;
                if (i == 0) {
                    p.moveTo(x1, y1);
                } else {
                    p.lineTo(x1, y1);
                }
                p.lineTo(x2, y2);
            }
            p.closePath();
            g.draw(p);
        }
    },
    SPARKLE {
        void draw(Graphics2D g) {
            star(g, 11, 12, 8.5, 2.2);
            star(g, 18.5, 5, 3, 0.9);
        }
    },
    STAR {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            for (int i = 0; i < 10; i++) {
                double a = -Math.PI / 2 + Math.PI * i / 5;
                double r = i % 2 == 0 ? 9 : 4;
                double x = 12 + Math.cos(a) * r, y = 12.6 + Math.sin(a) * r;
                if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            p.closePath();
            g.draw(p);
        }
    },
    HANGER {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(9.5, 6.5);
            p.curveTo(9.5, 4.5, 11, 3.5, 12, 3.5);
            p.curveTo(13.6, 3.5, 14.5, 4.6, 14.5, 6);
            p.curveTo(14.5, 7.5, 12, 8, 12, 10);
            p.lineTo(3.5, 16.5);
            p.quadTo(2.8, 18, 4.5, 18);
            p.lineTo(19.5, 18);
            p.quadTo(21.2, 18, 20.5, 16.5);
            p.lineTo(12, 10);
            g.draw(p);
        }
    },
    SLIDERS {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(4, 7, 20, 7));
            g.draw(new Line2D.Double(4, 12, 20, 12));
            g.draw(new Line2D.Double(4, 17, 20, 17));
            g.fill(new Ellipse2D.Double(13, 5, 4, 4));
            g.fill(new Ellipse2D.Double(6, 10, 4, 4));
            g.fill(new Ellipse2D.Double(11, 15, 4, 4));
        }
    },
    LOCK {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(5, 10.5, 14, 10, 3, 3));
            g.draw(new Arc2D.Double(8, 4, 8, 10, 0, 180, Arc2D.OPEN));
            g.draw(new Line2D.Double(8, 9, 8, 10.5));
            g.draw(new Line2D.Double(16, 9, 16, 10.5));
        }
    },
    UNLOCK {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(5, 10.5, 14, 10, 3, 3));
            g.draw(new Arc2D.Double(8, 4, 8, 10, 15, 165, Arc2D.OPEN));
            g.draw(new Line2D.Double(8, 9, 8, 10.5));
        }
    },
    MOVE {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(12, 3, 12, 21));
            g.draw(new Line2D.Double(3, 12, 21, 12));
            arrowHead(g, 12, 3, 0, -1);
            arrowHead(g, 12, 21, 0, 1);
            arrowHead(g, 3, 12, -1, 0);
            arrowHead(g, 21, 12, 1, 0);
        }
    },
    CAMERA {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(3, 8.5);
            p.quadTo(3, 7, 4.5, 7);
            p.lineTo(7.5, 7);
            p.lineTo(9, 4.5);
            p.lineTo(15, 4.5);
            p.lineTo(16.5, 7);
            p.lineTo(19.5, 7);
            p.quadTo(21, 7, 21, 8.5);
            p.lineTo(21, 18);
            p.quadTo(21, 19.5, 19.5, 19.5);
            p.lineTo(4.5, 19.5);
            p.quadTo(3, 19.5, 3, 18);
            p.closePath();
            g.draw(p);
            g.draw(new Ellipse2D.Double(8.5, 9.5, 7, 7));
        }
    },
    PLAY {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(7.5, 4.5);
            p.lineTo(19, 12);
            p.lineTo(7.5, 19.5);
            p.closePath();
            g.fill(p);
        }
    },
    PAUSE {
        void draw(Graphics2D g) {
            g.fill(new RoundRectangle2D.Double(6, 4.5, 4, 15, 1.5, 1.5));
            g.fill(new RoundRectangle2D.Double(14, 4.5, 4, 15, 1.5, 1.5));
        }
    },
    NEXT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(5.5, 5);
            p.lineTo(15, 12);
            p.lineTo(5.5, 19);
            p.closePath();
            g.fill(p);
            g.fill(new RoundRectangle2D.Double(15.5, 5, 3, 14, 1, 1));
        }
    },
    PREV {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(18.5, 5);
            p.lineTo(9, 12);
            p.lineTo(18.5, 19);
            p.closePath();
            g.fill(p);
            g.fill(new RoundRectangle2D.Double(5.5, 5, 3, 14, 1, 1));
        }
    },
    POWER {
        void draw(Graphics2D g) {
            g.draw(new Arc2D.Double(4, 5, 16, 16, 125, -250, Arc2D.OPEN));
            g.draw(new Line2D.Double(12, 3, 12, 11));
        }
    },
    BELL {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(6, 16.5);
            p.lineTo(6, 11);
            p.curveTo(6, 7.5, 8.7, 5, 12, 5);
            p.curveTo(15.3, 5, 18, 7.5, 18, 11);
            p.lineTo(18, 16.5);
            p.lineTo(19.5, 18);
            p.lineTo(4.5, 18);
            p.closePath();
            g.draw(p);
            g.draw(new Arc2D.Double(10, 18, 4, 3.5, 180, 180, Arc2D.OPEN));
        }
    },
    PIN {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 21);
            p.curveTo(12, 21, 5, 14.5, 5, 9.5);
            p.curveTo(5, 5.6, 8.1, 2.8, 12, 2.8);
            p.curveTo(15.9, 2.8, 19, 5.6, 19, 9.5);
            p.curveTo(19, 14.5, 12, 21, 12, 21);
            p.closePath();
            g.draw(p);
            g.draw(new Ellipse2D.Double(9.5, 7, 5, 5));
        }
    },
    SMILE {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            g.draw(new Arc2D.Double(7.5, 8.5, 9, 8, 200, 140, Arc2D.OPEN));
            g.fill(new Ellipse2D.Double(8.4, 8.4, 2.2, 2.2));
            g.fill(new Ellipse2D.Double(13.4, 8.4, 2.2, 2.2));
        }
    },
    INFO {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            g.draw(new Line2D.Double(12, 11, 12, 16.5));
            g.fill(new Ellipse2D.Double(10.9, 6.6, 2.2, 2.2));
        }
    },
    SUN {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(8, 8, 8, 8));
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                g.draw(new Line2D.Double(12 + Math.cos(a) * 6.5, 12 + Math.sin(a) * 6.5, 12 + Math.cos(a) * 9, 12 + Math.sin(a) * 9));
            }
        }
    },
    CLOUD {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(7, 18.5);
            p.curveTo(4.2, 18.5, 2.8, 16.2, 3.4, 14);
            p.curveTo(3.9, 12.2, 5.6, 11, 7.4, 11.3);
            p.curveTo(8, 7.8, 11, 5.5, 14.3, 6.2);
            p.curveTo(17.1, 6.8, 18.8, 9.2, 18.8, 11.8);
            p.curveTo(20.8, 12.2, 21.6, 14, 21.2, 15.8);
            p.curveTo(20.8, 17.5, 19.4, 18.5, 17.6, 18.5);
            p.closePath();
            g.draw(p);
        }
    },
    GRID {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(3.5, 3.5, 7, 7, 2, 2));
            g.draw(new RoundRectangle2D.Double(13.5, 3.5, 7, 7, 2, 2));
            g.draw(new RoundRectangle2D.Double(3.5, 13.5, 7, 7, 2, 2));
            g.draw(new RoundRectangle2D.Double(13.5, 13.5, 7, 7, 2, 2));
        }
    },
    LIST {
        void draw(Graphics2D g) {
            for (int i = 0; i < 3; i++) {
                g.fill(new Ellipse2D.Double(3.5, 5.8 + i * 5.5, 2.4, 2.4));
                g.draw(new Line2D.Double(9, 7 + i * 5.5, 20.5, 7 + i * 5.5));
            }
        }
    },
    CROSSHAIR {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(5, 5, 14, 14));
            g.draw(new Line2D.Double(12, 2, 12, 7));
            g.draw(new Line2D.Double(12, 17, 12, 22));
            g.draw(new Line2D.Double(2, 12, 7, 12));
            g.draw(new Line2D.Double(17, 12, 22, 12));
        }
    },
    HAND {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(8, 21);
            p.lineTo(6, 13);
            p.quadTo(5.5, 11, 7.2, 10.8);
            p.quadTo(8.6, 10.7, 9, 12.5);
            p.lineTo(9, 4.5);
            p.quadTo(9, 3, 10.5, 3);
            p.quadTo(12, 3, 12, 4.5);
            p.lineTo(12, 10);
            p.lineTo(12, 8.5);
            p.quadTo(12, 7, 13.5, 7);
            p.quadTo(15, 7, 15, 8.5);
            p.lineTo(15, 10.5);
            p.quadTo(15, 9.2, 16.4, 9.2);
            p.quadTo(18, 9.2, 18, 10.8);
            p.lineTo(18, 16);
            p.quadTo(18, 19, 16, 21);
            g.draw(p);
        }
    },
    MAGNET {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(5, 4);
            p.lineTo(5, 12);
            p.curveTo(5, 16.5, 8, 20, 12, 20);
            p.curveTo(16, 20, 19, 16.5, 19, 12);
            p.lineTo(19, 4);
            g.draw(p);
            g.draw(new Line2D.Double(5, 8, 9.5, 8));
            g.draw(new Line2D.Double(14.5, 8, 19, 8));
            Path2D q = new Path2D.Double();
            q.moveTo(9.5, 4);
            q.lineTo(9.5, 12);
            q.curveTo(9.5, 14, 10.5, 15, 12, 15);
            q.curveTo(13.5, 15, 14.5, 14, 14.5, 12);
            q.lineTo(14.5, 4);
            g.draw(q);
        }
    },

    KNIFE_KARAMBIT {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 15, 5, 5));
            g.draw(new Line2D.Double(7, 15, 10, 11));
            Path2D p = new Path2D.Double();
            p.moveTo(10, 11);
            p.curveTo(12, 6, 17, 3.5, 21, 5);
            p.curveTo(17, 6.5, 14.5, 9, 12.5, 12.5);
            p.closePath();
            g.draw(p);
        }
    },
    KNIFE_KATANA {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(3, 21, 7, 17));
            g.draw(new Line2D.Double(5.5, 15.5, 8.5, 18.5));
            Path2D p = new Path2D.Double();
            p.moveTo(7.5, 16.5);
            p.curveTo(12, 11, 16, 7, 21, 3);
            p.curveTo(17, 8, 13.5, 12, 9, 17.5);
            g.draw(p);
        }
    },
    KNIFE_DAGGER {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(4, 20, 8, 16));
            g.draw(new Line2D.Double(5.5, 13.5, 10.5, 18.5));
            Path2D p = new Path2D.Double();
            p.moveTo(8, 16);
            p.lineTo(18.5, 5.5);
            p.lineTo(20, 4);
            p.lineTo(19, 7.5);
            p.lineTo(9.5, 17);
            g.draw(p);
        }
    },
    KNIFE_BAYONET {
        void draw(Graphics2D g) {
            g.draw(new Line2D.Double(3, 21, 7, 17));
            g.draw(new Line2D.Double(4.5, 14.5, 9.5, 19.5));
            Path2D p = new Path2D.Double();
            p.moveTo(7, 17);
            p.lineTo(17.5, 6.5);
            p.lineTo(21, 3);
            p.lineTo(19.5, 7.5);
            p.lineTo(9, 18);
            g.draw(p);
            for (int i = 0; i < 3; i++) {
                double x = 10 + i * 1.6, y = 12.5 - i * 1.6;
                g.draw(new Line2D.Double(x, y, x - 0.9, y - 0.9));
            }
        }
    },
    SWORD {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(8.5, 15.5);
            p.lineTo(19, 5);
            p.lineTo(21, 3);
            p.lineTo(19, 5.5);
            p.lineTo(8.5, 15.5);
            p.lineTo(9.5, 16.5);
            p.lineTo(20.5, 5.5);
            p.lineTo(21, 3);
            g.draw(p);
            g.draw(new Line2D.Double(5.5, 13.5, 11, 19));
            g.draw(new Line2D.Double(8.5, 16.5, 4, 21));
            g.fill(new Ellipse2D.Double(2.5, 19.5, 3, 3));
        }
    },
    KNIFE_BUTTERFLY {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(3, 14, 3, 8, 1.5, 1.5));
            g.draw(new RoundRectangle2D.Double(7, 14, 3, 8, 1.5, 1.5));
            Path2D p = new Path2D.Double();
            p.moveTo(5, 14);
            p.lineTo(5, 4);
            p.lineTo(8.5, 2.5);
            p.lineTo(8.5, 14);
            g.draw(p);
        }
    },
    WING {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(4, 18);
            p.curveTo(6, 9, 13, 4, 21, 4);
            p.curveTo(19, 8, 17, 9.5, 14, 10);
            p.curveTo(16, 11, 15, 13, 12, 13.5);
            p.curveTo(13, 15, 11, 16.5, 8, 16.5);
            p.closePath();
            g.draw(p);
        }
    },
    HAT {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(2.5, 15, 19, 5));
            g.draw(new RoundRectangle2D.Double(7, 5, 10, 12, 2, 2));
            g.draw(new Line2D.Double(7, 13, 17, 13));
        }
    },
    CAPE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(8, 3);
            p.lineTo(16, 3);
            p.lineTo(19, 21);
            p.quadTo(12, 18.5, 5, 21);
            p.closePath();
            g.draw(p);
        }
    },
    SKULL {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(6, 17);
            p.curveTo(3, 15, 3, 11, 3.5, 9);
            p.curveTo(4.5, 4.5, 8, 3, 12, 3);
            p.curveTo(16, 3, 19.5, 4.5, 20.5, 9);
            p.curveTo(21, 11, 21, 15, 18, 17);
            p.lineTo(18, 20.5);
            p.lineTo(6, 20.5);
            p.closePath();
            g.draw(p);
            g.fill(new Ellipse2D.Double(7, 10, 3.5, 3.5));
            g.fill(new Ellipse2D.Double(13.5, 10, 3.5, 3.5));
        }
    },
    PERSON {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(9, 2.5, 6, 6));
            g.draw(new RoundRectangle2D.Double(8, 10, 8, 7, 2, 2));
            g.draw(new Line2D.Double(10, 17, 10, 21.5));
            g.draw(new Line2D.Double(14, 17, 14, 21.5));
            g.draw(new Line2D.Double(8, 11, 5, 15));
            g.draw(new Line2D.Double(16, 11, 19, 15));
        }
    },
    WAVE {
        void draw(Graphics2D g) {
            for (int k = 0; k < 2; k++) {
                Path2D p = new Path2D.Double();
                double y = 9 + k * 6;
                p.moveTo(3, y);
                p.curveTo(6, y - 3, 9, y - 3, 12, y);
                p.curveTo(15, y + 3, 18, y + 3, 21, y);
                g.draw(p);
            }
        }
    },
    /** Utility category: a wrench. */
    WRENCH {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(14.2, 9.8);
            p.lineTo(4.6, 19.4);
            p.curveTo(3.8, 20.2, 3.8, 21.1, 4.6, 21.4);
            p.curveTo(5.3, 22.2, 6.1, 22.1, 6.7, 21.5);
            p.lineTo(16.3, 11.9);
            g.draw(p);
            Path2D head = new Path2D.Double();
            head.moveTo(14.2, 9.8);
            head.curveTo(13.0, 6.8, 14.6, 3.4, 17.9, 2.8);
            head.curveTo(18.9, 2.6, 19.8, 2.7, 20.6, 3.1);
            head.lineTo(17.4, 6.3);
            head.lineTo(17.9, 8.2);
            head.lineTo(19.8, 8.7);
            head.lineTo(23.0, 5.5);
            head.curveTo(23.4, 6.4, 23.4, 7.3, 23.3, 8.2);
            head.curveTo(22.7, 11.5, 19.3, 13.1, 16.3, 11.9);
            g.draw(head);
        }
    },
    /** Configs category: three stacked layers. */
    LAYERS {
        void draw(Graphics2D g) {
            Path2D top = new Path2D.Double();
            top.moveTo(12, 3);
            top.lineTo(21, 7.5);
            top.lineTo(12, 12);
            top.lineTo(3, 7.5);
            top.closePath();
            g.draw(top);
            Path2D mid = new Path2D.Double();
            mid.moveTo(3, 12);
            mid.lineTo(12, 16.5);
            mid.lineTo(21, 12);
            g.draw(mid);
            Path2D bottom = new Path2D.Double();
            bottom.moveTo(3, 16.5);
            bottom.lineTo(12, 21);
            bottom.lineTo(21, 16.5);
            g.draw(bottom);
        }
    },
    /** The Shift key: an outlined up arrow. */
    SHIFT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 3.5);
            p.lineTo(20.5, 12.5);
            p.lineTo(15.5, 12.5);
            p.lineTo(15.5, 20);
            p.lineTo(8.5, 20);
            p.lineTo(8.5, 12.5);
            p.lineTo(3.5, 12.5);
            p.closePath();
            g.draw(p);
        }
    },
    /** Cosmetics category: a large and two small four-point stars. */
    SPARKLES {
        void draw(Graphics2D g) {
            star(g, 10, 13, 7.5, 2.0);
            star(g, 18.5, 5.5, 3.2, 0.9);
            star(g, 19, 17.5, 2.2, 0.6);
        }
    },
    /** A ringed planet (skies). */
    ORBIT {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(7, 7, 10, 10));
            AffineTransform old = g.getTransform();
            g.rotate(Math.toRadians(-22), 12, 12);
            g.draw(new Arc2D.Double(1.5, 8.6, 21, 6.8, -20, 220, Arc2D.OPEN));
            g.setTransform(old);
        }
    },
    /** A soft cloud with drifting lines (mist and haze). */
    MIST {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(6.5, 14);
            p.curveTo(3.5, 14, 3.5, 9.5, 6.5, 9.5);
            p.curveTo(7, 5.5, 13.5, 4.5, 15, 8.5);
            p.curveTo(19.5, 8, 20.5, 14, 16.5, 14);
            p.closePath();
            g.draw(p);
            g.draw(new Line2D.Double(5, 18, 15, 18));
            g.draw(new Line2D.Double(9, 21, 19, 21));
        }
    },
    /** A ghost (afterglow: the fallen dissolve into light). */
    GHOST {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(5, 21);
            p.lineTo(5, 11);
            p.curveTo(5, 2.5, 19, 2.5, 19, 11);
            p.lineTo(19, 21);
            p.lineTo(16.7, 19.2);
            p.lineTo(14.3, 21);
            p.lineTo(12, 19.2);
            p.lineTo(9.7, 21);
            p.lineTo(7.3, 19.2);
            p.closePath();
            g.draw(p);
            g.fill(new Ellipse2D.Double(8.6, 9.6, 2, 2.4));
            g.fill(new Ellipse2D.Double(13.4, 9.6, 2, 2.4));
        }
    },
    /** Heartbeat line (the FPS element). */
    PULSE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(2.5, 12.5);
            p.lineTo(7, 12.5);
            p.lineTo(9.5, 6);
            p.lineTo(13.5, 19);
            p.lineTo(16, 12.5);
            p.lineTo(21.5, 12.5);
            g.draw(p);
        }
    },
    /** Two stacked server units with status lights. */
    SERVER {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3.5, 4, 17, 7, 3, 3));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3.5, 13, 17, 7, 3, 3));
            g.fill(new Ellipse2D.Double(6.4, 6.6, 1.9, 1.9));
            g.fill(new Ellipse2D.Double(6.4, 15.6, 1.9, 1.9));
        }
    },
    HEART {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 20.5);
            p.curveTo(5, 15.5, 2.5, 12, 2.5, 8.5);
            p.curveTo(2.5, 5.5, 4.8, 3.5, 7.5, 3.5);
            p.curveTo(9.4, 3.5, 11, 4.6, 12, 6.3);
            p.curveTo(13, 4.6, 14.6, 3.5, 16.5, 3.5);
            p.curveTo(19.2, 3.5, 21.5, 5.5, 21.5, 8.5);
            p.curveTo(21.5, 12, 19, 15.5, 12, 20.5);
            p.closePath();
            g.fill(p);
        }
    },
    /** Stopwatch (the session timer). */
    TIMER {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(4, 5.5, 16, 16));
            Path2D p = new Path2D.Double();
            p.moveTo(9.5, 2.5);
            p.lineTo(14.5, 2.5);
            p.moveTo(12, 9.5);
            p.lineTo(12, 13.5);
            p.lineTo(14.8, 15);
            p.moveTo(18.5, 6);
            p.lineTo(20, 4.5);
            g.draw(p);
        }
    },
    /** A row of slots with the selected one raised (the custom hotbar). */
    HOTBAR {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(2.5, 13, 5, 5, 1.6, 1.6));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(9.5, 10.5, 5, 7.5, 1.6, 1.6));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(16.5, 13, 5, 5, 1.6, 1.6));
            Path2D p = new Path2D.Double();
            p.moveTo(10, 21);
            p.lineTo(14, 21);
            g.draw(p);
        }
    },
    /** A card with a tile and two lines of text (notifications). */
    TOAST {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(2.5, 6, 19, 12, 4, 4));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(5.5, 9, 6, 6, 2, 2));
            Path2D p = new Path2D.Double();
            p.moveTo(14, 10);
            p.lineTo(18.5, 10);
            p.moveTo(14, 14);
            p.lineTo(17, 14);
            g.draw(p);
        }
    },
    /** A hand-held phone. */
    PHONE {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(6.5, 2.5, 11, 19, 4.5, 4.5));
            Path2D p = new Path2D.Double();
            p.moveTo(10.5, 18.5);
            p.lineTo(13.5, 18.5);
            g.draw(p);
        }
    },
    /** A speech bubble. */
    CHAT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(7, 4);
            p.lineTo(17, 4);
            p.quadTo(21.5, 4, 21.5, 8.5);
            p.lineTo(21.5, 11.5);
            p.quadTo(21.5, 16, 17, 16);
            p.lineTo(12, 16);
            p.lineTo(7.5, 20.5);
            p.lineTo(7.5, 16);
            p.quadTo(2.5, 16, 2.5, 11.5);
            p.lineTo(2.5, 8.5);
            p.quadTo(2.5, 4, 7, 4);
            p.closePath();
            g.draw(p);
        }
    },
    /** A telephone handset (calls). */
    CALL {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(5, 3.5);
            p.lineTo(8.5, 3.5);
            p.lineTo(10.2, 8);
            p.lineTo(7.8, 9.8);
            p.curveTo(9, 12.6, 11.4, 15, 14.2, 16.2);
            p.lineTo(16, 13.8);
            p.lineTo(20.5, 15.5);
            p.lineTo(20.5, 19);
            p.quadTo(20.5, 20.8, 18.6, 20.6);
            p.curveTo(10.5, 19.8, 4.2, 13.5, 3.4, 5.4);
            p.quadTo(3.2, 3.5, 5, 3.5);
            p.closePath();
            g.draw(p);
        }
    },
    /** A window floating above its shadow (open in the air). */
    FLOAT {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3.5, 3, 17, 12, 4, 4));
            Path2D p = new Path2D.Double();
            p.moveTo(3.5, 7);
            p.lineTo(20.5, 7);
            p.moveTo(7, 20);
            p.quadTo(12, 17.8, 17, 20);
            g.draw(p);
        }
    },
    /** Two switches (the control centre). */
    SWITCHES {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4, 18, 7, 7, 7));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 13, 18, 7, 7, 7));
            g.fill(new Ellipse2D.Double(4.8, 5.8, 3.4, 3.4));
            g.fill(new Ellipse2D.Double(15.8, 14.8, 3.4, 3.4));
        }
    },
    /** A doughnut (Donut SMP). */
    DONUT {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 3, 18, 18));
            g.draw(new Ellipse2D.Double(9, 9, 6, 6));
            g.fill(new Ellipse2D.Double(6, 8, 1.8, 1.8));
            g.fill(new Ellipse2D.Double(12.5, 4.9, 1.8, 1.8));
            g.fill(new Ellipse2D.Double(17, 13, 1.8, 1.8));
            g.fill(new Ellipse2D.Double(8.4, 16.4, 1.8, 1.8));
        }
    },
    /** A snowflake with six arms. */
    SNOWFLAKE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            for (int i = 0; i < 6; i++) {
                double a = Math.PI * i / 3 + Math.PI / 6, c = Math.cos(a), s = Math.sin(a);
                p.moveTo(12, 12);
                p.lineTo(12 + 9 * c, 12 + 9 * s);
                for (int k = -1; k <= 1; k += 2) {
                    double b = a + k * 0.95;
                    p.moveTo(12 + 5.4 * c, 12 + 5.4 * s);
                    p.lineTo(12 + 5.4 * c + 3 * Math.cos(b), 12 + 5.4 * s + 3 * Math.sin(b));
                }
            }
            g.draw(p);
        }
    },
    /** A dot sending waves (streaming). */
    BROADCAST {
        void draw(Graphics2D g) {
            g.fill(new Ellipse2D.Double(9.8, 9.8, 4.4, 4.4));
            g.draw(new java.awt.geom.Arc2D.Double(6, 6, 12, 12, 130, 100, java.awt.geom.Arc2D.OPEN));
            g.draw(new java.awt.geom.Arc2D.Double(6, 6, 12, 12, -50, 100, java.awt.geom.Arc2D.OPEN));
            g.draw(new java.awt.geom.Arc2D.Double(2.2, 2.2, 19.6, 19.6, 130, 100, java.awt.geom.Arc2D.OPEN));
            g.draw(new java.awt.geom.Arc2D.Double(2.2, 2.2, 19.6, 19.6, -50, 100, java.awt.geom.Arc2D.OPEN));
        }
    },
    /** A window with its sidebar. */
    SIDEBAR {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4, 18, 16, 5, 5));
            Path2D p = new Path2D.Double();
            p.moveTo(9.5, 4);
            p.lineTo(9.5, 20);
            p.moveTo(5.8, 8);
            p.lineTo(6.8, 8);
            p.moveTo(5.8, 11);
            p.lineTo(6.8, 11);
            g.draw(p);
        }
    },
    /** A short line (minimise). */
    MINUS {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(5, 12);
            p.lineTo(19, 12);
            g.draw(p);
        }
    },
    /** Two corners pulling apart (zoom a window, give a page its own window). */
    EXPAND {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(13.5, 4);
            p.lineTo(20, 4);
            p.lineTo(20, 10.5);
            p.moveTo(20, 4);
            p.lineTo(13.5, 10.5);
            p.moveTo(10.5, 20);
            p.lineTo(4, 20);
            p.lineTo(4, 13.5);
            p.moveTo(4, 20);
            p.lineTo(10.5, 13.5);
            g.draw(p);
        }
    },
    SHIELD_SOLID {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 2);
            p.curveTo(15, 4.4, 18, 5, 21, 5);
            p.curveTo(21, 14, 18, 19.5, 12, 22);
            p.curveTo(6, 19.5, 3, 14, 3, 5);
            p.curveTo(6, 5, 9, 4.4, 12, 2);
            p.closePath();
            g.fill(p);
        }
    },
    DRUMSTICK {
        void draw(Graphics2D g) {
            java.awt.geom.Area a = new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(8.5, 1.5, 14, 14));
            Path2D p = new Path2D.Double();
            p.moveTo(9.2, 6);
            p.lineTo(18, 14.8);
            p.curveTo(14, 16.5, 11.5, 16, 9.4, 17);
            p.lineTo(7, 14.6);
            p.curveTo(8, 12, 7.8, 10, 9.2, 6);
            p.closePath();
            a.add(new java.awt.geom.Area(p));
            Path2D bone = new Path2D.Double();
            bone.moveTo(7.4, 13.2);
            bone.lineTo(10.8, 16.6);
            bone.lineTo(6.6, 20.8);
            bone.lineTo(3.2, 17.4);
            bone.closePath();
            a.add(new java.awt.geom.Area(bone));
            a.add(new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(1.4, 15.6, 4.6, 4.6)));
            a.add(new java.awt.geom.Area(new java.awt.geom.Ellipse2D.Double(3.8, 18, 4.6, 4.6)));
            g.fill(a);
        }
    },
    BUBBLES {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.Ellipse2D.Double(3, 7, 13, 13));
            g.fill(new java.awt.geom.Ellipse2D.Double(16, 2.5, 6, 6));
            g.draw(new java.awt.geom.Arc2D.Double(6, 10, 7, 7, 100, 70, java.awt.geom.Arc2D.OPEN));
        }
    },
    HORSESHOE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(6, 20.5);
            p.curveTo(1.5, 12, 4, 4, 12, 4);
            p.curveTo(20, 4, 22.5, 12, 18, 20.5);
            java.awt.Stroke old = g.getStroke();
            g.setStroke(new java.awt.BasicStroke(4f, java.awt.BasicStroke.CAP_BUTT, java.awt.BasicStroke.JOIN_ROUND));
            g.draw(p);
            g.setStroke(old);
        }
    },
    UNDO {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(8, 4.5);
            p.lineTo(3.5, 9);
            p.lineTo(8, 13.5);
            p.moveTo(3.5, 9);
            p.lineTo(14.5, 9);
            p.curveTo(18.5, 9, 20.5, 11.6, 20.5, 14.5);
            p.curveTo(20.5, 17.4, 18.5, 20, 14.5, 20);
            p.lineTo(9, 20);
            g.draw(p);
        }
    },
    REDO {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(16, 4.5);
            p.lineTo(20.5, 9);
            p.lineTo(16, 13.5);
            p.moveTo(20.5, 9);
            p.lineTo(9.5, 9);
            p.curveTo(5.5, 9, 3.5, 11.6, 3.5, 14.5);
            p.curveTo(3.5, 17.4, 5.5, 20, 9.5, 20);
            p.lineTo(15, 20);
            g.draw(p);
        }
    },
    /** Two crossed blades (combo, fights). */
    SWORDS {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(4, 3.5);
            p.lineTo(16.5, 16);
            p.moveTo(13.5, 18.5);
            p.lineTo(19, 13);
            p.moveTo(17, 17);
            p.lineTo(20.5, 20.5);
            p.moveTo(20, 3.5);
            p.lineTo(7.5, 16);
            p.moveTo(10.5, 18.5);
            p.lineTo(5, 13);
            p.moveTo(7, 17);
            p.lineTo(3.5, 20.5);
            g.draw(p);
        }
    },
    CALENDAR {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4.5, 18, 16.5, 5, 5));
            Path2D p = new Path2D.Double();
            p.moveTo(3, 9.5);
            p.lineTo(21, 9.5);
            p.moveTo(8, 2.5);
            p.lineTo(8, 6);
            p.moveTo(16, 2.5);
            p.lineTo(16, 6);
            g.draw(p);
            g.fill(new java.awt.geom.Ellipse2D.Double(6.8, 13, 3, 3));
        }
    },
    /** A seedling with two leaves. */
    SPROUT {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(7, 21);
            p.lineTo(17, 21);
            p.moveTo(11, 21);
            p.curveTo(11.4, 16, 11.6, 13, 13, 9.5);
            g.draw(p);
            Path2D a = new Path2D.Double();
            a.moveTo(13, 9.5);
            a.curveTo(13, 5, 16, 3, 21, 3);
            a.curveTo(21, 7.5, 18, 10, 13, 9.5);
            g.draw(a);
            Path2D b = new Path2D.Double();
            b.moveTo(11.6, 14);
            b.curveTo(11, 9.5, 8, 8, 3.5, 8.2);
            b.curveTo(3.6, 12.6, 6.6, 14.8, 11.6, 14);
            g.draw(b);
        }
    },
    /** Two letters of different scripts. */
    TRANSLATE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(2.5, 5.5);
            p.lineTo(13, 5.5);
            p.moveTo(7.7, 3);
            p.lineTo(7.7, 5.5);
            p.moveTo(11, 5.5);
            p.curveTo(9.8, 9.4, 6.8, 12.6, 3, 14.2);
            p.moveTo(4.8, 8);
            p.curveTo(6, 10.6, 8.2, 12.7, 10.8, 13.8);
            p.moveTo(11.5, 21);
            p.lineTo(16.4, 10);
            p.lineTo(21.3, 21);
            p.moveTo(13.2, 17.4);
            p.lineTo(19.6, 17.4);
            g.draw(p);
        }
    },
    /** A person on the move in a wheelchair. */
    ACCESSIBILITY {
        void draw(Graphics2D g) {
            g.fill(new Ellipse2D.Double(12.4, 1.8, 4, 4));
            Path2D p = new Path2D.Double();
            p.moveTo(7, 8.2);
            p.lineTo(10.6, 6.8);
            p.lineTo(14, 9);
            p.lineTo(11.6, 13.2);
            p.lineTo(17.4, 13.2);
            p.lineTo(18.6, 19.6);
            p.moveTo(14.4, 9.4);
            p.lineTo(18.4, 9.6);
            g.draw(p);
            g.draw(new java.awt.geom.Arc2D.Double(4, 11.4, 10, 10, 110, 235, java.awt.geom.Arc2D.OPEN));
        }
    },
    /** A fir tree. */
    TREE {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 2.5);
            p.lineTo(16.5, 8.5);
            p.lineTo(14.5, 8.5);
            p.lineTo(19, 14);
            p.lineTo(16.5, 14);
            p.lineTo(20, 18.5);
            p.lineTo(4, 18.5);
            p.lineTo(7.5, 14);
            p.lineTo(5, 14);
            p.lineTo(9.5, 8.5);
            p.lineTo(7.5, 8.5);
            p.closePath();
            g.draw(p);
            g.draw(new Line2D.Double(12, 18.5, 12, 21.5));
        }
    },
    /** A pumpkin with a face. */
    PUMPKIN {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3, 6.5, 18, 14));
            g.draw(new Line2D.Double(12, 6.5, 13.5, 3));
            Path2D p = new Path2D.Double();
            p.moveTo(7, 12.5);
            p.lineTo(10, 12.5);
            p.lineTo(8.5, 10);
            p.closePath();
            p.moveTo(14, 12.5);
            p.lineTo(17, 12.5);
            p.lineTo(15.5, 10);
            p.closePath();
            g.fill(p);
            g.draw(new Arc2D.Double(8, 12, 8, 5, 180, 180, Arc2D.OPEN));
        }
    },
    /** A bursting firework. */
    FIREWORK {
        void draw(Graphics2D g) {
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4, c = Math.cos(a), s = Math.sin(a), far = i % 2 == 0 ? 9.5 : 7.5;
                g.draw(new Line2D.Double(12 + c * 4, 12 + s * 4, 12 + c * far, 12 + s * far));
            }
            g.fill(new Ellipse2D.Double(10.7, 10.7, 2.6, 2.6));
        }
    },
    /** A house (the browser's home button). */
    WEB_HOME {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(3.5, 11.5);
            p.lineTo(12, 4);
            p.lineTo(20.5, 11.5);
            p.moveTo(6, 10);
            p.lineTo(6, 20);
            p.lineTo(18, 20);
            p.lineTo(18, 10);
            g.draw(p);
        }
    },
    /** A loudspeaker with waves. */
    WEB_SOUND {
        void draw(Graphics2D g) {
            speaker(g);
            g.draw(new Arc2D.Double(10.5, 8.5, 7, 7, -48, 96, Arc2D.OPEN));
            g.draw(new Arc2D.Double(8, 5, 14, 14, -48, 96, Arc2D.OPEN));
        }
    },
    /** A loudspeaker that is off. */
    WEB_MUTED {
        void draw(Graphics2D g) {
            speaker(g);
            g.draw(new Line2D.Double(16, 9.5, 21, 14.5));
            g.draw(new Line2D.Double(21, 9.5, 16, 14.5));
        }
    },
    /** A window with a small one in its corner (the mini player). */
    WEB_MINI {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(2.5, 4.5, 19, 15, 4, 4));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(11.5, 11.5, 7.5, 5.5, 2, 2));
        }
    },
    HANDSET {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(6.2, 3.2);
            p.curveTo(7.6, 2.8, 8.4, 3.3, 9, 4.6);
            p.lineTo(10.2, 7.4);
            p.curveTo(10.7, 8.6, 10.4, 9.4, 9.5, 10.1);
            p.lineTo(8.6, 10.8);
            p.curveTo(9.6, 12.9, 11.1, 14.4, 13.2, 15.4);
            p.lineTo(13.9, 14.5);
            p.curveTo(14.6, 13.6, 15.4, 13.3, 16.6, 13.8);
            p.lineTo(19.4, 15);
            p.curveTo(20.7, 15.6, 21.2, 16.4, 20.8, 17.8);
            p.curveTo(20.2, 20.1, 18.8, 21.2, 16.6, 20.9);
            p.curveTo(9.3, 19.9, 4.1, 14.7, 3.1, 7.4);
            p.curveTo(2.8, 5.2, 3.9, 3.8, 6.2, 3.2);
            p.closePath();
            g.fill(p);
        }
    },
    MIC {
        void draw(Graphics2D g) {
            g.fill(new java.awt.geom.RoundRectangle2D.Double(8.5, 2.5, 7, 12, 7, 7));
            Path2D p = new Path2D.Double();
            p.moveTo(5, 11.5);
            p.curveTo(5, 20.5, 19, 20.5, 19, 11.5);
            p.moveTo(12, 18.4);
            p.lineTo(12, 21.5);
            p.moveTo(8.5, 21.5);
            p.lineTo(15.5, 21.5);
            g.draw(p);
        }
    },
    MIC_OFF {
        void draw(Graphics2D g) {
            MIC.draw(g);
            slash(g);
        }
    },
    VIDEO_CAM {
        void draw(Graphics2D g) {
            g.fill(new java.awt.geom.RoundRectangle2D.Double(2, 6, 13.5, 12, 5, 5));
            Path2D p = new Path2D.Double();
            p.moveTo(17, 10.4);
            p.lineTo(20.6, 7.6);
            p.curveTo(21.4, 7, 22, 7.4, 22, 8.2);
            p.lineTo(22, 15.8);
            p.curveTo(22, 16.6, 21.4, 17, 20.6, 16.4);
            p.lineTo(17, 13.6);
            p.closePath();
            g.fill(p);
        }
    },
    VIDEO_CAM_OFF {
        void draw(Graphics2D g) {
            VIDEO_CAM.draw(g);
            slash(g);
        }
    },
    SEND {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 19.5);
            p.lineTo(12, 5);
            p.moveTo(5.8, 11);
            p.lineTo(12, 4.8);
            p.lineTo(18.2, 11);
            g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(p);
            g.setStroke(stroke());
        }
    },
    SPEECH {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(12, 3.2);
            p.curveTo(18, 3.2, 21.8, 6.9, 21.8, 11.4);
            p.curveTo(21.8, 16, 18, 19.6, 12, 19.6);
            p.curveTo(10.8, 19.6, 9.7, 19.5, 8.7, 19.2);
            p.curveTo(7.4, 20.3, 5.6, 21.2, 3.6, 21.2);
            p.curveTo(4.4, 20.2, 5, 19, 5, 17.5);
            p.curveTo(3.2, 16, 2.2, 13.9, 2.2, 11.4);
            p.curveTo(2.2, 6.9, 6, 3.2, 12, 3.2);
            p.closePath();
            g.fill(p);
        }
    },
    KEYPAD {
        void draw(Graphics2D g) {
            for (int i = 0; i < 9; i++) {
                g.fill(new Ellipse2D.Double(4 + i % 3 * 6.2, 4 + i / 3 * 6.2, 3.6, 3.6));
            }
        }
    },
    PICTURE {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3, 4, 18, 16, 5, 5));
            g.fill(new Ellipse2D.Double(6.8, 7.4, 3.4, 3.4));
            Path2D p = new Path2D.Double();
            p.moveTo(3.6, 17.4);
            p.lineTo(8.6, 13.2);
            p.lineTo(11.6, 15.8);
            p.lineTo(16, 11);
            p.lineTo(20.8, 15.6);
            g.draw(p);
        }
    },
    PERSON_ADD {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(5.6, 3.6, 7.6, 7.6));
            Path2D p = new Path2D.Double();
            p.moveTo(2.6, 20.4);
            p.curveTo(3, 12.8, 15.8, 12.8, 16.2, 20.4);
            p.moveTo(19, 7);
            p.lineTo(19, 13);
            p.moveTo(16, 10);
            p.lineTo(22, 10);
            g.draw(p);
        }
    },
    NO_ENTRY {
        void draw(Graphics2D g) {
            g.draw(new Ellipse2D.Double(3.2, 3.2, 17.6, 17.6));
            Path2D p = new Path2D.Double();
            p.moveTo(6, 6);
            p.lineTo(18, 18);
            g.draw(p);
        }
    },
    QR_CODE {
        void draw(Graphics2D g) {
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3.4, 3.4, 6.4, 6.4, 2, 2));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(14.2, 3.4, 6.4, 6.4, 2, 2));
            g.draw(new java.awt.geom.RoundRectangle2D.Double(3.4, 14.2, 6.4, 6.4, 2, 2));
            Path2D p = new Path2D.Double();
            p.moveTo(14.4, 14.4);
            p.lineTo(16.4, 14.4);
            p.moveTo(20.6, 14.4);
            p.lineTo(20.6, 17);
            p.moveTo(14.4, 18);
            p.lineTo(14.4, 20.6);
            p.moveTo(18, 20.6);
            p.lineTo(20.6, 20.6);
            g.draw(p);
        }
    },
    SPEAKER {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(3, 9.4);
            p.lineTo(6.6, 9.4);
            p.lineTo(11.4, 5.2);
            p.lineTo(11.4, 18.8);
            p.lineTo(6.6, 14.6);
            p.lineTo(3, 14.6);
            p.closePath();
            g.fill(p);
            g.draw(p);
            g.draw(new java.awt.geom.Arc2D.Double(10.4, 8, 6, 8, -60, 120, java.awt.geom.Arc2D.OPEN));
            g.draw(new java.awt.geom.Arc2D.Double(10.8, 4.6, 10, 14.8, -60, 120, java.awt.geom.Arc2D.OPEN));
        }
    },
    VOLUME {
        void draw(Graphics2D g) {
            speaker(g);
            g.draw(new Arc2D.Double(10.5, 8, 6.5, 8, -55, 110, Arc2D.OPEN));
            g.draw(new Arc2D.Double(9.5, 4.5, 11.5, 15, -55, 110, Arc2D.OPEN));
        }
    },
    VOLUME_OFF {
        void draw(Graphics2D g) {
            speaker(g);
            g.draw(new Line2D.Double(15.5, 9.5, 20.5, 14.5));
            g.draw(new Line2D.Double(20.5, 9.5, 15.5, 14.5));
        }
    },
    GIFT {
        void draw(Graphics2D g) {
            g.draw(new RoundRectangle2D.Double(3.5, 8, 17, 4.5, 1.6, 1.6));
            g.draw(new RoundRectangle2D.Double(5, 12.5, 14, 8, 2.2, 2.2));
            g.draw(new Line2D.Double(12, 8, 12, 20.5));
            Path2D p = new Path2D.Double();
            p.moveTo(12, 8);
            p.curveTo(10.5, 2.5, 5.5, 2.5, 6.6, 6);
            p.curveTo(7.1, 7.6, 9.5, 8, 12, 8);
            p.curveTo(14.5, 8, 16.9, 7.6, 17.4, 6);
            p.curveTo(18.5, 2.5, 13.5, 2.5, 12, 8);
            g.draw(p);
        }
    },
    TROPHY {
        void draw(Graphics2D g) {
            Path2D p = new Path2D.Double();
            p.moveTo(7, 3.5);
            p.lineTo(17, 3.5);
            p.lineTo(17, 8.5);
            p.curveTo(17, 12, 14.8, 14, 12, 14);
            p.curveTo(9.2, 14, 7, 12, 7, 8.5);
            p.closePath();
            p.moveTo(7, 5.5);
            p.curveTo(2.5, 5, 3, 10.5, 7.6, 10.8);
            p.moveTo(17, 5.5);
            p.curveTo(21.5, 5, 21, 10.5, 16.4, 10.8);
            p.moveTo(12, 14);
            p.lineTo(12, 17.5);
            p.moveTo(8, 20.5);
            p.curveTo(8.2, 18.2, 9.8, 17.5, 12, 17.5);
            p.curveTo(14.2, 17.5, 15.8, 18.2, 16, 20.5);
            p.closePath();
            g.draw(p);
        }
    };

    abstract void draw(Graphics2D g);

    private static void speaker(Graphics2D g) {
        Path2D p = new Path2D.Double();
        p.moveTo(3, 9.5);
        p.lineTo(6.5, 9.5);
        p.lineTo(11.5, 5);
        p.lineTo(11.5, 19);
        p.lineTo(6.5, 14.5);
        p.lineTo(3, 14.5);
        p.closePath();
        g.draw(p);
    }

    /** A line across an icon with a gap around it (off, muted). */
    static void slash(Graphics2D g) {
        Path2D p = new Path2D.Double();
        p.moveTo(4, 3.6);
        p.lineTo(20.4, 20);
        java.awt.Composite old = g.getComposite();
        g.setComposite(java.awt.AlphaComposite.Clear);
        g.setStroke(new BasicStroke(5.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(p);
        g.setComposite(old);
        g.setStroke(stroke());
        g.draw(p);
    }

    static void star(Graphics2D g, double cx, double cy, double r, double inner) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy - r);
        p.quadTo(cx + inner * 0.4, cy - inner * 0.4, cx + r, cy);
        p.quadTo(cx + inner * 0.4, cy + inner * 0.4, cx, cy + r);
        p.quadTo(cx - inner * 0.4, cy + inner * 0.4, cx - r, cy);
        p.quadTo(cx - inner * 0.4, cy - inner * 0.4, cx, cy - r);
        p.closePath();
        g.draw(p);
    }

    static void arrowHead(Graphics2D g, double x, double y, double dx, double dy) {
        AffineTransform old = g.getTransform();
        g.translate(x, y);
        g.rotate(Math.atan2(dy, dx));
        Path2D p = new Path2D.Double();
        p.moveTo(-3, -3);
        p.lineTo(0, 0);
        p.lineTo(-3, 3);
        g.draw(p);
        g.setTransform(old);
    }

    /** Stroke used by the icon set (scaled with the canvas). */
    static BasicStroke stroke() {
        return new BasicStroke(1.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }
}
