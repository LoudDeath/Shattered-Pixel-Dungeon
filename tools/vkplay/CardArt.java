// SPDX-License-Identifier: GPL-3.0-or-later
// Original 96x30 pixel loops. Run java tools/vkplay/CardArt.java from the project root.
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;

class CardArt {
    static final int W = 96, H = 30, FRAMES = 32;
    static Graphics2D g;
    static int t;
    static double phase;
    static void rect(int color, int x, int y, int w, int h) {
        g.setColor(new Color(color));
        g.fillRect(x, y, w, h);
    }
    static void line(int color, int x, int y, int x2, int y2) {
        g.setColor(new Color(color));
        g.drawLine(x, y, x2, y2);
    }
    static void disc(int color, int x, int y, int r) {
        for (int i = -r; i <= r; i++) {
            int dx = (int)Math.sqrt(r*r-i*i);
            rect(color,x-dx,y+i,2*dx+1,1);
        }
    }
    static void sky(int... bands) {
        for (int i=0; i<bands.length; i++) rect(bands[i],0,i*H/bands.length,W,H);
    }
    static void hills(int color, int base, double freq, int height) {
        for (int x=0; x<W; x++) {
            int y = base + (int)(height*Math.sin(x*freq) + 1.7*Math.cos(x*freq*2.7));
            rect(color,x,y,1,H-y);
        }
    }
    static void city() {
        sky(0x48254c,0x79355b,0xb34955,0xec6b45,0xffac5d,0xffcc76);
        disc(0xea644a,56,14,14);
        disc(0xff9a4f,56,14,11);
        disc(0xffeb9c,56,14,9);
        for (int i=0; i<7; i++) {
            int x = (t + 13*i)%32-10;
            rect(0xf78157,x+32*(i%3),4+i*2,9+i,1);
        }
        Random rng = new Random(87);
        for (int layer=0; layer<2; layer++) {
            for (int x=-3; x<W;) {
                int w = 4+rng.nextInt(7);
                int y = 16+layer*4+rng.nextInt(6)-Math.abs(50-x)/5;
                int wall = layer==0 ? 0x92394b : 0x431e38;
                rect(wall,x,y,w,H);
                rect(wall,x+2,y-2,w/2,2);
                rect(wall,x+2,y-4,1,6);
                for (int dx=1; dx<w-1; dx+=3) for(int j=y+2; j<27; j+=4)
                    if(rng.nextBoolean()) rect(layer==0 ? 0xc65346 : 0xf78545,x+dx,j,1,2);
                x+=w+1;
            }
        }
        int ink=0x1d152b;
        for(int x : new int[]{10,80}) {
            rect(ink,x,3,2,27);
            rect(ink,x-5,6,12,1);
            rect(ink,x-3,4,1,3);
            rect(ink,x+4,4,1,3);
        }
        for (int x=0; x<70; x++) {
            rect(ink,10+x,6+(int)(7*Math.sin(Math.PI*x/70)),1,1);
            rect(ink,7+x,5+(int)(4*Math.sin(Math.PI*x/70)),1,1);
        }
        hills(ink,27,0.25,2);
        // Vanishing road and a broken highway sign.
        for(int y=23;y<H;y++) rect(0x793342,50-(y-23)*2,y,4+4*(y-23),1);
        rect(0xffb156,51,26,2,2);
        rect(ink,30,17,2,13);
        for(int i=-5;i<=5;i++) rect(ink,30-5+Math.abs(i),15+i,11-2*Math.abs(i),1);
        for(int i=-4;i<=4;i++) rect(0xffbd55,30-4+Math.abs(i),15+i,9-2*Math.abs(i),1);
        rect(ink,30,12,1,4);
        rect(ink,30,17,1,1);
        for(int i=0; i<23; i++) {
            int age=(t+i*7)%32;
            int x=(i*41+age/3)%W;
            if(age<26) rect(age<14?0xffdb73:0xff7846,x,29-age,1,age%5==1?2:1);
        }
    }
    static void factory() {
        sky(0x18254b,0x26456c,0x3e6682,0x719398,0xecad68);
        disc(0xffcf70,23,9,6);
        for(int x=1;x<W;x+=9) rect(0xffe0b2,x,x*7%8,1,1);
        hills(0x415873,14,0.22,4);
        hills(0x293853,19,0.15,3);
        int ink=0x121728;
        for(int x : new int[]{7,38,77}) {
            int y=x==38 ? 7 : 12;
            for(int i=0; i<4; i++) {
                int age = (t+8*i)%32;
                disc(0x637997,x+2+age/3,y-1-age/3,1+age/9);
            }
            rect(ink,x,y,6,20);
            rect(0x6a6774,x+1,y+1,2,13);
            rect(0xf79c44,x-1,y,8,2);
            rect(0xffdc73,x+1,y,3,1);
            rect(ink,x,y+5,6,1);
        }
        for(int x=0; x<96; x+=17) {
            int y=16+(x%5);
            rect(ink,x,y,16,14);
            rect(0x586279,x+1,y+1,14,2);
            for(int i=0; i<4; i++) rect(0xffab43,x+2+i*3,y+4,2,2);
        }
        // Rotary turbine with four copper vanes and animated belts.
        disc(ink,59,15,12);
        disc(0xa06649,59,15,10);
        disc(0xfdba59,59,15,9);
        disc(0x262742,59,15,8);
        for(int k=0;k<4;k++) {
            double a=phase/4+k*Math.PI/2;
            for(int r=4;r<=7;r++) {
                int x=59+(int)Math.round(Math.cos(a+0.07*r)*r);
                int y=15+(int)Math.round(Math.sin(a+0.07*r)*r);
                rect(r==7?0xffefa0:0xfb943b,x-1,y-1,3,3);
            }
        }
        disc(ink,59,15,3);
        disc(0xffed95,59,15,2);
        rect(ink,0,25,W,5);
        for (int x=t%8-8; x<W; x+=8) {
            rect(0x506178,x,26,7,3);
            rect(0xefa242,x+1,26,3,1);
            rect(0xffda73,x+3,27,2,1);
            rect(0xefa242,x+1,28,3,1);
        }
        for(int i=0;i<6;i++) {
            int a=(t+i*6)%16;
            if(a<12) rect(0xffd065,84+a/2,22-a,1,1);
        }
    }
    static void garden() {
        sky(0x279abb,0x58c9ce,0x8be4c8,0xf5eb94);
        disc(0xffed96,72,8,6);
        for(int x=t-32; x<96; x+=32) {
            int y=6;
            disc(0xfff1c1,x,y,3);
            disc(0xfff1c1,x+4,y,2);
            rect(0xfff1c1,x-5,y,13,2);
        }
        hills(0x75af57,14,0.11,3);
        hills(0x348563,19,0.17,4);
        // Barn and turning windmill.
        rect(0x853936,12,15,17,9);
        rect(0xf36c3e,13,15,15,8);
        rect(0x602e34,17,17,6,7);
        for(int i=0;i<8;i++) rect(i<2 ? 0xffc674:0xb54d34,19-i,8+i,3+2*i,1);
        rect(0x4f4345,77,11,3,12);
        for(int i=0;i<4;i++) {
            double a=phase/4+i*Math.PI/2;
            for(int r=1;r<=8;r++) {
                int x=78+(int)Math.round(r*Math.cos(a));
                int y=11+(int)Math.round(r*Math.sin(a));
                rect(0xfff7ce,x,y,r>4?2:1,r>4?2:1);
            }
        }
        disc(0x844531,78,11,1);
        rect(0xd67b3a,0,23,W,7);
        for (int x=0; x<W; x+=9) {
            rect(0x964a34,x,26,5,2);
            rect(0xffb754,x+4,24,3,1);
            disc(0x376232,x,22,3);
            disc(0x8cc740,x+1,20,2);
            rect(0xe4ee76,x+1,19,2,1);
        }
        int y=17+(int)Math.round(1.5*Math.sin(phase*2));
        int ink=0x55302c;
        rect(ink,47,y-14,2,7);
        for(int i=0;i<2;i++) {
            int x=40+i*12;
            rect(0x276032,x,y-14,7,5);
            rect(0x9fe246,x+1,y-14,5,3);
            rect(0x438d38,x+3,y-11,4,1);
        }
        disc(ink,48,y,10);
        disc(0xc87833,48,y,9);
        disc(0xffba55,47,y-1,8);
        rect(0xffef99,43,y-6,5,2);
        rect(0xbd6835,53,y-4,2,1);
        int blink=t==22 ? 1:3;
        rect(ink,43,y-1,2,blink);
        rect(ink,51,y-1,2,blink);
        rect(0xec7545,41,y+2,3,1);
        rect(0xec7545,52,y+2,3,1);
        rect(ink,46,y+3,5,1);
        rect(ink,47,y+4,3,1);
        for(int i=0;i<7;i++) {
            int age=(t+7*i)%32;
            int x=(i*17+age/4)%W;
            if(x<36 || x>60) rect(0xffffb1,x,28-age*2/3,1,1);
        }
    }
    public static void main(String[] args) throws Exception {
        BufferedImage atlas=new BufferedImage(W*3, H*FRAMES, BufferedImage.TYPE_INT_RGB);
        for(t=0;t<FRAMES;t++) {
            phase=t*Math.PI*2/FRAMES;
            for(int i=0;i<3;i++) {
                g=(Graphics2D)atlas.getGraphics().create(i*W,t*H,W,H);
                if(i==0) city();
                if(i==1) factory();
                if(i==2) garden();
                g.dispose();
            }
        }
        Path file=Path.of("desktop/src/vkplay/resources/interfaces/vk_cards.png");
        Files.createDirectories(file.getParent());
        ImageIO.write(atlas, "png", file.toFile());
    }
}
