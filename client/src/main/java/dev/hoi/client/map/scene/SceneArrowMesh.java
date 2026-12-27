package dev.hoi.client.map.scene;

import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.io.IOException;
import java.util.*;
import java.util.function.DoubleBinaryOperator;
import java.util.function.Predicate;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class SceneArrowMesh {
    public enum Part { WHOLE, OUTLINE, INNER }
    public record Look(double start,double end,double uv,double head,double repeat,double minimum,int full,double gap,int teeth,int left,int right) {
        public Look(double start,double end,double uv,double head,double repeat,double minimum,int full){this(start,end,uv,head,repeat,minimum,full,0,0,0,0);}
        public double scale(int samples){return samples<full?minimum+(1-minimum)*samples/full:1;}
        double width(double along){return (start+(end-start)*along)/2;}
        public double body(double along){return width(along)*uv;}
    }
    public record Path(double[] x,double[] y,double[] z,double[] nx,double[] nz,double[] lengths) {
        public static Path of(double[] xs,double[] ys,double[] zs){
            double[] x=new double[xs.length],y=ys==null?null:new double[xs.length],z=new double[xs.length];int n=0;
            for(int i=0;i<xs.length;i++)if(n==0||Math.hypot(xs[i]-x[n-1],zs[i]-z[n-1])>1e-4){x[n]=xs[i];z[n]=zs[i];if(y!=null)y[n]=ys[i];n++;}
            var lengths=new double[n];for(int i=1;i<n;i++)lengths[i]=lengths[i-1]+Math.hypot(x[i]-x[i-1],z[i]-z[i-1]);
            var nx=new double[n];var nz=new double[n];
            for(int i=0;i<n&&n>1;i++){
                int a=Math.max(1,i),b=Math.min(n-1,i+1);double before=lengths[a]-lengths[a-1],after=lengths[b]-lengths[b-1];
                double ax=(x[a]-x[a-1])/before,az=(z[a]-z[a-1])/before,bx=(x[b]-x[b-1])/after,bz=(z[b]-z[b-1])/after,sx=ax+bx,sz=az+bz,size=Math.hypot(sx,sz);
                if(size<1e-6){nx[i]=-bz;nz[i]=bx;continue;}
                double miter=1/Math.max(.5,(ax*sx+az*sz)/size);nx[i]=-sz/size*miter;nz[i]=sx/size*miter;
            }
            return new Path(Arrays.copyOf(x,n),y==null?null:Arrays.copyOf(y,n),Arrays.copyOf(z,n),nx,nz,lengths);
        }
        public static Path curve(double x0,double z0,double y0,double x1,double z1,double y1,double bend,double rise,boolean terrain){
            double dx=x1-x0,dz=z1-z0,cx=(x0+x1)/2+dz*bend,cz=(z0+z1)/2-dx*bend;double[] x=new double[65],y=new double[65],z=new double[65];
            for(int i=0;i<65;i++){double t=i/64.,u=1-t;x[i]=u*u*x0+2*u*t*cx+t*t*x1;y[i]=y0+(y1-y0)*t+rise*4*t*u;z[i]=u*u*z0+2*u*t*cz+t*t*z1;}
            return of(x,terrain?null:y,z);
        }
        public double length(){return lengths.length==0?0:lengths[lengths.length-1];}
        int segment(double s){int i=Arrays.binarySearch(lengths,s);return Math.clamp(i<0?-i-2:i,0,lengths.length-2);}
        double[] at(double s,DoubleBinaryOperator surface){
            int i=segment(s);double t=(s-lengths[i])/(lengths[i+1]-lengths[i]),px=x[i]+(x[i+1]-x[i])*t,pz=z[i]+(z[i+1]-z[i])*t;
            return new double[]{px,y==null?surface.applyAsDouble(px,pz):y[i]+(y[i+1]-y[i])*t,pz};
        }
        public double[] at(double s){return at(s,(px,pz)->0);}
        public Path part(double from,double to){
            var spots=DoubleStream.concat(DoubleStream.concat(DoubleStream.of(from),Arrays.stream(lengths).filter(s->s>from&&s<to)),DoubleStream.of(to)).mapToObj(this::at).toList();
            return of(spots.stream().mapToDouble(spot->spot[0]).toArray(),null,spots.stream().mapToDouble(spot->spot[2]).toArray());
        }
        double bend(int corner){
            int last=lengths.length-1;boolean closed=x[0]==x[last]&&z[0]==z[last];if(!closed&&(corner==0||corner==last))return 0;
            int a=corner==0?last-1:corner-1,b=corner==last?0:corner;double before=lengths[a+1]-lengths[a],after=lengths[b+1]-lengths[b];
            double ax=(x[a+1]-x[a])/before,az=(z[a+1]-z[a])/before,bx=(x[b+1]-x[b])/after,bz=(z[b+1]-z[b])/after;return Math.clamp((ax*bz-az*bx)/Math.max(1e-6,1+ax*bx+az*bz),-1.75,1.75);
        }
        public double[] nearest(double px,double pz){
            double[] result={Double.MAX_VALUE,0};
            for(int i=0;i<lengths.length-1;i++){
                double dx=x[i+1]-x[i],dz=z[i+1]-z[i],t=Math.clamp(((px-x[i])*dx+(pz-z[i])*dz)/(dx*dx+dz*dz),0,1),distance=Math.hypot(px-x[i]-dx*t,pz-z[i]-dz*t);
                if(distance<result[0]){result[0]=distance;result[1]=lengths[i]+(lengths[i+1]-lengths[i])*t;}
            }
            return result;
        }
    }
    public record Glyph(FormattedCharSequence text,float x,float y,float angle,float width) {}
    public record View(Matrix4f projection,Vec3 camera,Vector3fc forward,int width,int height) {
        public static View current(){
            var client=Minecraft.getInstance();var camera=client.gameRenderer.mainCamera();return new View(camera.getViewRotationProjectionMatrix(new Matrix4f()),camera.position(),camera.forwardVector(),client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());
        }
        float[] point(Path route,double s){double[] at=route.at(s,SceneArrowMesh::surface);return Double.isNaN(at[1])?null:screen(projection,camera,forward,at[0],at[1],at[2],width,height);}
    }
    public static final int PHASES=16;
    private static final double STEP=.5,PIECE=32,LABEL_STEP=.25,STRIPES=25*Math.sqrt(.5),PERIOD=2*Math.PI/STRIPES,FINEST_STRIPE=4,FAR_BODY=.7;
    private record Skin(String name,int variant,Part part,int phase) {}
    private static final Map<Skin,Optional<Identifier>> TEXTURES=new HashMap<>();
    private SceneArrowMesh() {}
    public static double surface(double x,double z){
        var level=Minecraft.getInstance().level;int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
        if(level==null||!level.hasChunk(bx>>4,bz>>4))return Double.NaN;
        var top=new BlockPos(bx,level.getHeight(Heightmap.Types.WORLD_SURFACE,bx,bz)-1,bz);var shape=level.getBlockState(top).getShape(level,top);return top.getY()+(shape.isEmpty()?1:shape.max(Direction.Axis.Y))+.08;
    }
    public static float[] vertices(Path path,Look look,double scale,double from,double to,DoubleBinaryOperator surface){
        var out=new FloatArrayList();double total=path.length();if(to-from<1e-6)return out.toFloatArray();
        if(look.repeat()>0){line(out,path,look,scale,from,to,surface);return out.toFloatArray();}
        double body=Math.max(0,total-look.head()/4*scale),tip=look.width(body/total)*scale;
        int columns=Math.max(1,(int)Math.ceil(Math.max(tip,Math.max(look.body(0),look.body(1))*scale))),k=path.segment(from);var quad=new float[32];
        for(double s=from;s<to-1e-6;){
            boolean head=s>=body-1e-6;double end=path.lengths()[k+1],next=Math.min(Math.min(to,end),(Math.floor(s/STEP+1e-6)+1)*STEP);if(!head)next=Math.min(next,body);
            if(next-s>1e-6){
                for(int column=0;column<columns;column++){
                    boolean loaded=true;
                    for(int corner=0;corner<4;corner++){
                        double at=corner<2?s:next,v=(column+(corner==1||corner==2?1:0))/(double)columns,width=head?tip:look.body(at/total)*scale;
                        double u=head?.5+(at-body)/(total-body)/2:at/body/2,t=(at-path.lengths()[k])/(end-path.lengths()[k]),side=(v-.5)*width;
                        double x=path.x()[k]+(path.x()[k+1]-path.x()[k])*t+(path.nx()[k]+(path.nx()[k+1]-path.nx()[k])*t)*side,z=path.z()[k]+(path.z()[k+1]-path.z()[k])*t+(path.nz()[k]+(path.nz()[k+1]-path.nz()[k])*t)*side;
                        double y=path.y()==null?surface.applyAsDouble(x,z):path.y()[k]+(path.y()[k+1]-path.y()[k])*t;if(Double.isNaN(y)){loaded=false;break;}
                        int o=corner*8;quad[o]=(float)x;quad[o+1]=(float)y;quad[o+2]=(float)z;quad[o+3]=(float)Math.clamp(u,.001,.999);quad[o+4]=(float)Math.clamp(head?v:.5+(v-.5)*look.uv(),.001,.999);quad[o+6]=1;
                    }
                    if(loaded)out.addElements(out.size(),quad);
                }
            }
            if(next>=end-1e-6&&k<path.lengths().length-2)k++;
            s=next;
        }
        return out.toFloatArray();
    }
    private static void line(FloatArrayList out,Path path,Look look,double scale,double from,double to,DoubleBinaryOperator surface){
        double step=look.repeat()/4;var at=path.lengths();
        for(int k=path.segment(from);k<at.length-1&&at[k]<to-1e-6;k++){
            double start=at[k],size=at[k+1]-start,x=path.x()[k],z=path.z()[k],dx=(path.x()[k+1]-x)/size,dz=(path.z()[k+1]-z)/size,half=look.body((start+size/2)/path.length())*scale/2,first=path.bend(k),last=path.bend(k+1);
            double low=from>start+1e-6?from-start:-half*Math.abs(first),high=to<at[k+1]-1e-6?to-start:size+half*Math.abs(last),begin=0,end=size,rate=1/step,base=start/step;
            if(look.teeth()>0){
                begin=half*Math.abs(first)*(first>0?look.right():look.left());end=Math.max(begin,size-half*Math.abs(last)*(last>0?look.right():look.left()));
                double fit=(end-begin)/step*look.teeth(),count=Math.floor(fit);if(fit*fit>count*(count+1))count++;if(fit<.5)count=0;rate=count==0?0:count/look.teeth()/(end-begin);base=look.gap()-begin*rate;
            }
            for(double[] slab:look.teeth()>0?new double[][]{{low,begin},{begin,end},{end,high}}:new double[][]{{low,high}}){
                double a=Math.max(low,slab[0]),b=Math.min(high,slab[1]);if(b-a<1e-6)continue;var strip=cut(cut(new double[]{a,-half,a,half,b,half,b,-half},1,-first,0),-1,-last,size);
                double west=Double.MAX_VALUE,north=west,east=-west,south=east;
                for(int i=0;i<strip.length;i+=2){double px=x+dx*strip[i]-dz*strip[i+1],pz=z+dz*strip[i]+dx*strip[i+1];west=Math.min(west,px);east=Math.max(east,px);north=Math.min(north,pz);south=Math.max(south,pz);}
                for(double cx=Math.floor(west+1e-6);cx<east-1e-6;cx++)for(double cz=Math.floor(north+1e-6);cz<south-1e-6;cz++){
                    var cell=cut(cut(cut(cut(strip,dx,-dz,x-cx),-dx,dz,cx+1-x),dz,dx,z-cz),-dz,-dx,cz+1-z);double y=cell.length<6?Double.NaN:surface.applyAsDouble(cx+.5,cz+.5);if(Double.isNaN(y))continue;
                    int count=cell.length/2;
                    for(int i=1;i<count-1;i+=2)for(int corner:new int[]{0,i,i+1,Math.min(i+2,count-1)}){
                        double along=cell[corner*2],side=cell[corner*2+1];
                        out.addElements(out.size(),new float[]{(float)(x+dx*along-dz*side),(float)y,(float)(z+dz*along+dx*side),(float)(base+(look.teeth()>0?Math.clamp(along,begin,end):along)*rate),(float)Math.clamp(.5+side/half/2,.001,.999),0,1,0});
                    }
                }
            }
        }
    }
    private static double[] cut(double[] shape,double a,double b,double c){
        var kept=new DoubleArrayList();
        for(int i=0;i<shape.length;i+=2){
            int j=(i+2)%shape.length;double here=a*shape[i]+b*shape[i+1]+c,next=a*shape[j]+b*shape[j+1]+c;
            if(here>1e-9){kept.add(shape[i]);kept.add(shape[i+1]);}
            if(here>1e-9!=next>1e-9){double t=here/(here-next);kept.add(shape[i]+(shape[j]-shape[i])*t);kept.add(shape[i+1]+(shape[j+1]-shape[i+1])*t);}
        }
        return kept.toDoubleArray();
    }
    public static AABB[] areas(Path path,Look look,double scale){
        var areas=new AABB[(int)Math.ceil(path.length()/PIECE)];double margin=Math.max(look.width(0),look.width(1))*scale;
        for(int i=0;i<path.lengths().length-1;i++){
            var area=new AABB(Math.min(path.x()[i],path.x()[i+1])-margin,-64,Math.min(path.z()[i],path.z()[i+1])-margin,Math.max(path.x()[i],path.x()[i+1])+margin,512,Math.max(path.z()[i],path.z()[i+1])+margin);
            for(int piece=(int)(path.lengths()[i]/PIECE);piece<areas.length&&piece*PIECE<path.lengths()[i+1];piece++)areas[piece]=areas[piece]==null?area:areas[piece].minmax(area);
        }
        return areas;
    }
    public static SceneMesh.SceneTile piece(Path path,Look look,double scale,int index){return tile(vertices(path,look,scale,index*PIECE,Math.min(path.length(),(index+1)*PIECE),SceneArrowMesh::surface));}
    public static SceneMesh.SceneTile tile(float[] v){
        if(v.length==0)return null;var bounds=new AABB(v[0],v[1],v[2],v[0],v[1],v[2]);
        for(int i=8;i<v.length;i+=8)bounds=bounds.minmax(new AABB(v[i],v[i+1],v[i+2],v[i],v[i+1],v[i+2]));
        return new SceneMesh.SceneTile(Material.GRAY,bounds.inflate(.01),v,List.of());
    }
    static double stripe(double along,double v,double phase){
        double mask=Math.clamp(1.7*Math.cos((1-along*5+phase*PERIOD+Math.min(v,1-v))*STRIPES),0,1);return 1-mask*mask*(3-2*mask);
    }
    public static int phase(double seconds,double speed,double size){return size<FINEST_STRIPE?PHASES:Math.floorMod((int)Math.floor(seconds*speed*5/PERIOD*PHASES),PHASES);}
    public static double stripeSize(View view,Path path,Look look,double scale){
        double body=path.length()-look.head()/4*scale;if(body<=0)return 0;
        double reach=Math.min(LABEL_STEP,body/2);var before=view.point(path,body/2-reach);var after=view.point(path,body/2+reach);
        return before==null||after==null?Double.MAX_VALUE:Math.hypot(after[0]-before[0],after[1]-before[1])/reach/2*body*PERIOD/5;
    }
    public static Identifier texture(String name,int variant,Part part,boolean arrow,int phase){
        var skin=new Skin(name,variant,part,phase);var known=TEXTURES.get(skin);if(known!=null)return known.orElse(null);
        Identifier created=null;try{created=masked(name,variant,part,arrow,phase,Identifier.parse("hoi:map/"+name+"_masked_"+variant+"_"+part.name().toLowerCase(Locale.ROOT)+(phase<0?"":"_"+phase)));}catch(IOException missing){}
        TEXTURES.put(skin,Optional.ofNullable(created));return created;
    }
    public static void clear(){for(var texture:TEXTURES.values())texture.ifPresent(id->Minecraft.getInstance().getTextureManager().release(id));TEXTURES.clear();}
    private static Identifier masked(String name,int variant,Part part,boolean arrow,int phase,Identifier id) throws IOException {
        var client=Minecraft.getInstance();var resources=client.getResourceManager();
        try(var input=resources.open(Identifier.parse("hoi:textures/gui/map/"+name+"_mask_"+variant+".png"));var mask=NativeImage.read(input);var patternInput=resources.open(Identifier.parse("hoi:textures/gui/map/"+name+"_pattern_"+variant+".png"))){
            var pattern=NativeImage.read(patternInput);int width=pattern.getWidth(),height=pattern.getHeight();
            try{
                if(width!=mask.getWidth()||height!=mask.getHeight())throw new IOException("Map arrow source texture dimensions differ");
                for(int y=0;y<height;y++)for(int x=0;x<width;x++){
                    int pixel=pattern.getPixel(x,y),m=mask.getPixel(x,y);double u=(x+.5)/width,outline=part==Part.INNER?0:m>>16&255,inner=part==Part.OUTLINE?0:m>>8&255;
                    if(phase>=0&&u<.5)inner*=phase==PHASES?FAR_BODY:stripe(u*2,(y+.5)/height,phase/(double)PHASES);
                    double alpha=(pixel>>>24)*(m>>>24)/65025.*Math.min(255,outline+inner)*(arrow?Math.min(1,u*10):1);pattern.setPixel(x,y,(int)Math.round(alpha)<<24|pixel&0xffffff);
                }
                var dynamic=new DynamicTexture(()->"HOI original map arrow mask and pattern "+id,pattern);
                try{client.getTextureManager().register(id,dynamic);}catch(RuntimeException|Error failure){dynamic.close();throw failure;}
                return id;
            }catch(IOException|RuntimeException|Error failure){pattern.close();throw failure;}
        }
    }
    public static float[] screen(Matrix4f projection,Vec3 camera,Vector3fc forward,double x,double y,double z,int width,int height){
        var relative=new Vec3(x,y,z).subtract(camera);
        if(relative.x*forward.x()+relative.y*forward.y()+relative.z*forward.z()<=0)return null;
        var point=projection.transformProject(relative.toVector3f());if(!point.isFinite())return null;
        return new float[]{(point.x+1)*width/2,(1-point.y)*height/2};
    }
    public static <T> Optional<T> pointed(List<T> pieces,Predicate<T> mouse,boolean covered){return covered?Optional.empty():pieces.reversed().stream().filter(mouse).findFirst();}
    public static List<Path> straight(Path path,int limit,DoubleBinaryOperator surface){
        var x=path.x();var z=path.z();var routes=new ArrayList<Path>();
        for(boolean upright:new boolean[]{false,true})IntStream.range(0,x.length-1).filter(i->Math.abs(z[i+1]-z[i])>Math.abs(x[i+1]-x[i])==upright).boxed().sorted(Comparator.comparingDouble(i->path.lengths()[i]-path.lengths()[i+1])).limit(limit).forEach(i->{
            double y=surface.applyAsDouble((x[i]+x[i+1])/2,(z[i]+z[i+1])/2);routes.add(Path.of(new double[]{x[i],x[i+1]},new double[]{y,y},new double[]{z[i],z[i+1]}));
        });
        return routes;
    }
    public static List<Path> text(Path path,double radius,DoubleBinaryOperator surface){
        if(path.length()==0)return List.of();int count=(int)Math.ceil(path.length()/LABEL_STEP)+1,window=(int)Math.round(radius/LABEL_STEP);double[] x=new double[count],y=new double[count],z=new double[count];
        for(int i=0;i<count;i++){double[] at=path.at(Math.min(path.length(),i*LABEL_STEP),(px,pz)->0);x[i]=at[0];y[i]=at[1];z[i]=at[2];}
        for(int pass=0;pass<2&&window>0;pass++){x=mean(x,window);z=mean(z,window);}
        if(path.y()==null)for(int i=0;i<count;i++)y[i]=surface.applyAsDouble(x[i],z[i]);
        int[] run=run(x);var kept=Path.of(Arrays.copyOfRange(x,run[0],run[1]),Arrays.copyOfRange(y,run[0],run[1]),Arrays.copyOfRange(z,run[0],run[1]));return window>0?List.of(kept):List.of(kept,Path.of(x,y,z));
    }
    private static double[] mean(double[] values,int window){
        var sums=new double[values.length+1];for(int i=0;i<values.length;i++)sums[i+1]=sums[i]+values[i];var result=new double[values.length];
        for(int i=0;i<values.length;i++){int reach=Math.min(window,Math.min(i,values.length-1-i));result[i]=(sums[i+reach+1]-sums[i-reach])/(2*reach+1);}return result;
    }
    private static int[] run(double[] x){
        var signs=new double[x.length-1];for(int i=0;i<signs.length;i++)signs[i]=Math.signum(x[i+1]-x[i]);
        while(true){
            var starts=new IntArrayList();for(int i=0;i<=signs.length;i++)if(i==0||i==signs.length||signs[i]!=signs[i-1])starts.add(i);
            int least=-1,beside=-1,longest=0;
            for(int i=0;i<starts.size()-1;i++){
                int size=size(starts,i),before=size(starts,i-1),after=size(starts,i+1);if(size>size(starts,longest))longest=i;
                if(size*4<Math.max(before,after)&&(least<0||size<size(starts,least))){least=i;beside=before>after?i-1:i+1;}
            }
            if(least<0)return new int[]{starts.getInt(longest),starts.getInt(longest+1)+1};
            Arrays.fill(signs,starts.getInt(least),starts.getInt(least+1),signs[starts.getInt(beside)]);
        }
    }
    private static int size(IntArrayList starts,int run){return run<0||run>=starts.size()-1?0:starts.getInt(run+1)-starts.getInt(run);}
    public static List<Glyph> label(View view,List<Path> routes,boolean curved,double offset,double spread,List<String> texts,List<Glyph> placed){
        for(String text:texts){var letters=Letters.of(text);for(var route:routes){
            var glyphs=label(view,route,curved,offset,spread,letters);if(!glyphs.isEmpty()&&glyphs.stream().noneMatch(glyph->placed.stream().anyMatch(other->Math.hypot(glyph.x()-other.x(),glyph.y()-other.y())<UiText.MIN_HEIGHT)))return glyphs;
        }}
        return List.of();
    }
    private record Letters(List<FormattedCharSequence> glyphs,List<Float> advances,double half) {
        static Letters of(String text){
            var font=Minecraft.getInstance().font;float scale=UiText.scale(font);var glyphs=new ArrayList<FormattedCharSequence>();var advances=new ArrayList<Float>();
            Language.getInstance().getVisualOrder(Tooltips.officerText(text)).accept((index,style,code)->{FormattedCharSequence glyph=sink->sink.accept(0,style,code);glyphs.add(glyph);advances.add(font.width(glyph)*scale);return true;});
            return new Letters(glyphs,advances,advances.stream().mapToDouble(Float::doubleValue).sum()/2);
        }
    }
    private static List<Glyph> label(View view,Path route,boolean curved,double offset,double spread,Letters letters){
        double half=letters.half();if(half==0||route.length()==0)return List.of();
        double middle=route.length()/2,near=Math.min(LABEL_STEP*2,middle);var before=view.point(route,middle-near);var after=view.point(route,middle+near);if(before==null||after==null||Math.hypot(after[0]-before[0],after[1]-before[1])*middle<near*half)return List.of();
        boolean reversed=Math.abs(after[0]-before[0])*3<Math.abs(after[1]-before[1])?after[1]>before[1]:after[0]<before[0];double anchor=middle+(reversed?-offset:offset);if(anchor<0||anchor>route.length())return List.of();
        var line=new ArrayDeque<float[]>();double behind=0,taken=0;
        for(int side=-1;side<=1;side+=2){
            double s=anchor,covered=0;var last=view.point(route,anchor);if(last==null)return List.of();if(side<0)line.add(last);
            while(covered<half){
                double next=Math.clamp(s+side*LABEL_STEP,0,route.length());var at=next==s?null:view.point(route,next);if(at==null)return List.of();
                covered+=Math.hypot(at[0]-last[0],at[1]-last[1]);if(side<0!=reversed)line.addFirst(at);else line.addLast(at);last=at;s=next;
            }
            if(side<0!=reversed)behind=covered;taken+=Math.abs(s-anchor);
        }
        if(taken<spread)return List.of();
        var points=List.copyOf(line);var cumulative=new double[points.size()];for(int i=1;i<cumulative.length;i++)cumulative[i]=cumulative[i-1]+Math.hypot(points.get(i)[0]-points.get(i-1)[0],points.get(i)[1]-points.get(i-1)[1]);
        double s=behind-half;var result=new ArrayList<Glyph>();
        if(!curved){
            var from=along(points,cumulative,s);var to=along(points,cumulative,s+half*2);double size=Math.hypot(to[0]-from[0],to[1]-from[1]),dx=(to[0]-from[0])/size*half,dy=(to[1]-from[1])/size*half;float cx=(from[0]+to[0])/2,cy=(from[1]+to[1])/2;
            points=List.of(new float[]{(float)(cx-dx),(float)(cy-dy)},new float[]{(float)(cx+dx),(float)(cy+dy)});cumulative=new double[]{0,half*2};s=0;
        }
        for(int i=0;i<letters.glyphs().size();i++){
            float advance=letters.advances().get(i);var from=along(points,cumulative,s);var to=along(points,cumulative,s+advance);var at=along(points,cumulative,s+advance/2);s+=advance;
            result.add(new Glyph(letters.glyphs().get(i),at[0],at[1],(float)Math.atan2(to[1]-from[1],to[0]-from[0]),advance));
        }
        return List.copyOf(result);
    }
    private static float[] along(List<float[]> points,double[] cumulative,double s){
        int k=Arrays.binarySearch(cumulative,s);k=Math.clamp(k<0?-k-2:k,0,points.size()-2);double size=cumulative[k+1]-cumulative[k];float t=(float)(size==0?0:Math.clamp((s-cumulative[k])/size,0,1));var a=points.get(k);var b=points.get(k+1);
        return new float[]{a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t};
    }
    public static void draw(GuiGraphicsExtractor g,List<Glyph> glyphs){
        var font=Minecraft.getInstance().font;float scale=UiText.scale(font),pixel=Minecraft.getInstance().getWindow().getGuiScale();
        for(var glyph:glyphs){
            float x=-glyph.width()/2-.5f,y=-font.lineHeight*scale/2;boolean level=Math.abs(glyph.angle())<.01f;
            g.pose().pushMatrix();g.pose().translate(level?Math.round((glyph.x()+x)*pixel)/pixel-x:glyph.x(),level?Math.round((glyph.y()+y)*pixel)/pixel-y:glyph.y());if(!level)g.pose().rotate(glyph.angle());
            UiText.outlined(g,font,glyph.text(),x,y,glyph.width()+1,scale,0xffffffff,false,0);
            g.pose().popMatrix();
        }
    }
}
