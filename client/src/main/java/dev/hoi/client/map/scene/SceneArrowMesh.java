package dev.hoi.client.map.scene;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class SceneArrowMesh {
    public record Curve(double x0,double z0,double y0,double x1,double z1,double y1,double bend,double rise,boolean terrain) {
        public double length(){return Math.hypot(x1-x0,z1-z0);}
        double[] at(double t){
            double dx=x1-x0,dz=z1-z0,cx=(x0+x1)/2+dz*bend,cz=(z0+z1)/2-dx*bend,u=1-t;
            return new double[]{u*u*x0+2*u*t*cx+t*t*x1,y0+(y1-y0)*t+rise*4*t*u,u*u*z0+2*u*t*cz+t*t*z1};
        }
        double[] direction(double t){
            double dx=x1-x0,dz=z1-z0,cx=(x0+x1)/2+dz*bend,cz=(z0+z1)/2-dx*bend;
            double tx=2*(1-t)*(cx-x0)+2*t*(x1-cx),tz=2*(1-t)*(cz-z0)+2*t*(z1-cz),n=Math.hypot(tx,tz);
            return new double[]{tx/n,tz/n};
        }
        double[] lengths(){
            var result=new double[65];double[] last=at(0);
            for(int i=1;i<result.length;i++){double[] next=at(i/64.);result[i]=result[i-1]+Math.hypot(next[0]-last[0],next[2]-last[2]);last=next;}
            return result;
        }
    }
    public record Glyph(FormattedCharSequence text,float x,float y,float angle,float width) {}
    private SceneArrowMesh() {}
    static double parameter(double[] lengths,double s){
        int last=lengths.length-1;if(s<=0)return 0;if(s>=lengths[last])return 1;
        int i=1;while(lengths[i]<s)i++;
        return (i-1+(s-lengths[i-1])/(lengths[i]-lengths[i-1]))/last;
    }
    public static double surface(double x,double z){
        var level=Minecraft.getInstance().level;int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
        return level!=null&&level.hasChunk(bx>>4,bz>>4)?level.getHeight(Heightmap.Types.WORLD_SURFACE,bx,bz)+.04:Double.NaN;
    }
    static double[] point(Curve curve,double t){double[] p=curve.at(t);if(curve.terrain())p[1]=surface(p[0],p[2]);return p;}
    public static float[] vertices(Curve curve,double startWidth,double endWidth,double headWidth,double headLength){
        var lengths=curve.lengths();double total=lengths[lengths.length-1],head=Math.min(total,headLength),body=total-head;var out=new FloatArrayList();
        strip(out,curve,lengths,0,body,startWidth,endWidth,.001,.499,.295,.705);
        strip(out,curve,lengths,body,total,headWidth,headWidth,.501,.998,.001,.998);
        return out.toFloatArray();
    }
    private static void strip(FloatArrayList out,Curve curve,double[] lengths,double from,double to,double startWidth,double endWidth,double u0,double u1,double v0,double v1){
        if(to-from<1e-6)return;
        int segments=Math.clamp((int)Math.ceil((to-from)*2),1,128);
        for(int i=0;i<segments;i++){
            var corners=new double[4][];
            for(int corner=0;corner<4;corner++){
                int step=corner>=2?i+1:i;double t=parameter(lengths,from+(to-from)*step/segments),side=(corner==1||corner==2?1:-1)*(startWidth+(endWidth-startWidth)*step/segments)/2;
                double[] p=curve.at(t),d=curve.direction(t);double x=p[0]-d[1]*side,z=p[2]+d[0]*side,y=curve.terrain()?surface(x,z):p[1];
                if(Double.isNaN(y)){corners=null;break;}
                corners[corner]=new double[]{x,y,z,u0+(u1-u0)*step/segments,corner==1||corner==2?v1:v0};
            }
            if(corners==null)continue;
            for(var c:corners){out.add((float)c[0]);out.add((float)c[1]);out.add((float)c[2]);out.add((float)c[3]);out.add((float)c[4]);out.add(0);out.add(1);out.add(0);}
        }
    }
    public static Identifier masked(Identifier maskId,Identifier patternId,Identifier id) throws IOException {
        var client=Minecraft.getInstance();
        try(var input=client.getResourceManager().open(maskId);var mask=NativeImage.read(input);var patternInput=client.getResourceManager().open(patternId)){
            var pattern=NativeImage.read(patternInput);
            try{
                if(pattern.getWidth()!=mask.getWidth()||pattern.getHeight()!=mask.getHeight())throw new IOException("Map arrow source texture dimensions differ");
                for(int y=0;y<pattern.getHeight();y++)for(int x=0;x<pattern.getWidth();x++){
                    int pixel=pattern.getPixel(x,y),m=mask.getPixel(x,y),alpha=(pixel>>>24)*(m>>>24)/255*Math.min(255,(m>>16&255)+(m>>8&255))/255;
                    pattern.setPixel(x,y,alpha<<24|pixel&0xffffff);
                }
                var dynamic=new DynamicTexture(()->"HOI original map arrow mask and pattern "+id,pattern);
                try{client.getTextureManager().register(id,dynamic);}catch(RuntimeException|Error failure){dynamic.close();throw failure;}
                return id;
            }catch(IOException|RuntimeException|Error failure){pattern.close();throw failure;}
        }
    }
    public static SceneMesh.SceneTile tile(float[] v){
        if(v.length==0)return null;var bounds=new AABB(v[0],v[1],v[2],v[0],v[1],v[2]);
        for(int i=8;i<v.length;i+=8)bounds=bounds.minmax(new AABB(v[i],v[i+1],v[i+2],v[i],v[i+1],v[i+2]));
        return new SceneMesh.SceneTile(Material.DEPLOYMENT,bounds.inflate(.01),v,List.of());
    }
    public static float[] screen(Matrix4f projection,Vec3 camera,Vector3fc forward,double x,double y,double z,int width,int height){
        var relative=new Vec3(x,y,z).subtract(camera);
        if(relative.x*forward.x()+relative.y*forward.y()+relative.z*forward.z()<=0)return null;
        var point=projection.transformProject(relative.toVector3f());if(!point.isFinite())return null;
        return new float[]{(point.x+1)*width/2,(1-point.y)*height/2};
    }
    public static List<Glyph> label(Curve curve,String text,Matrix4f projection,Vec3 camera,Vector3fc forward,int width,int height){
        if(text.isEmpty())return List.of();
        var lengths=curve.lengths();double total=lengths[lengths.length-1];int count=48;var xs=new float[count+1];var ys=new float[count+1];
        for(int i=0;i<=count;i++){
            double[] p=point(curve,parameter(lengths,total*i/count));if(Double.isNaN(p[1]))return List.of();
            var at=screen(projection,camera,forward,p[0],p[1],p[2],width,height);if(at==null)return List.of();
            xs[i]=at[0];ys[i]=at[1];
        }
        if(xs[count]<xs[0])for(int i=0,j=count;i<j;i++,j--){float x=xs[i],y=ys[i];xs[i]=xs[j];ys[i]=ys[j];xs[j]=x;ys[j]=y;}
        var cumulative=new float[count+1];for(int i=1;i<=count;i++)cumulative[i]=cumulative[i-1]+(float)Math.hypot(xs[i]-xs[i-1],ys[i]-ys[i-1]);
        if(cumulative[count]<1)return List.of();
        var font=Minecraft.getInstance().font;float scale=UiText.scale(font);var glyphs=new ArrayList<FormattedCharSequence>();var advances=new ArrayList<Float>();
        Language.getInstance().getVisualOrder(Tooltips.officerText(text)).accept((index,style,code)->{FormattedCharSequence glyph=sink->sink.accept(0,style,code);glyphs.add(glyph);advances.add(font.width(glyph)*scale);return true;});
        float textWidth=0;for(float advance:advances)textWidth+=advance;
        float s=cumulative[count]/2-textWidth/2;var result=new ArrayList<Glyph>();
        for(int i=0;i<glyphs.size();i++){
            float center=s+advances.get(i)/2;s+=advances.get(i);int k=0;while(k<count-1&&cumulative[k+1]<center)k++;
            float dx=xs[k+1]-xs[k],dy=ys[k+1]-ys[k],segment=cumulative[k+1]-cumulative[k],f=segment==0?0:(center-cumulative[k])/segment;
            result.add(new Glyph(glyphs.get(i),xs[k]+dx*f,ys[k]+dy*f,(float)Math.atan2(dy,dx),advances.get(i)));
        }
        return List.copyOf(result);
    }
    public static void draw(GuiGraphicsExtractor g,List<Glyph> glyphs){
        var font=Minecraft.getInstance().font;float scale=UiText.scale(font);
        for(var glyph:glyphs){
            g.pose().pushMatrix();g.pose().translate(glyph.x(),glyph.y());g.pose().rotate(glyph.angle());
            UiText.outlined(g,font,glyph.text(),-glyph.width()/2-.5f,-font.lineHeight*scale/2,glyph.width()+1,scale,0xffffffff,false,0);
            g.pose().popMatrix();
        }
    }
}
