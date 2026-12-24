package dev.hoi.client.map.scene;

public final class SceneArrowColor {
    private SceneArrowColor() {}
    public static int line(int rgb,double emphasis){return shaded(rgb,emphasis,2,1.5);}
    public static int arrow(int rgb,double emphasis){return shaded(rgb,emphasis,1.5,1);}
    private static int shaded(int rgb,double emphasis,double saturation,double value){
        double[] color={(rgb>>16&255)/255.,(rgb>>8&255)/255.,(rgb&255)/255.};
        if(emphasis>1)color=mixed(color,adjusted(color,1.3,1.6),emphasis-1);
        else if(emphasis<1)color=mixed(adjusted(color,.4,.4),color,emphasis);
        color=adjusted(color,saturation,value);int result=(int)Math.round(255*(.4+.6*Math.min(1,emphasis)));
        for(double component:color)result=result<<8|(int)Math.round(255*Math.clamp(component,0,1));
        return result;
    }
    private static double[] mixed(double[] from,double[] to,double amount){
        var result=new double[3];for(int i=0;i<3;i++)result[i]=from[i]+(to[i]-from[i])*amount;return result;
    }
    private static double[] adjusted(double[] color,double saturation,double value){
        double high=Math.max(color[0],Math.max(color[1],color[2])),low=Math.min(color[0],Math.min(color[1],color[2]));
        var result=new double[3];double strength=high==low?0:(high-low)/high*saturation;
        for(int i=0;i<3;i++)result[i]=high*value*(1-strength*(high==low?0:(high-color[i])/(high-low)));
        return result;
    }
    public static int faded(int argb,double alpha){return (int)Math.round((argb>>>24)*alpha)<<24|argb&0xffffff;}
    public static double blink(double seconds){double dip=(Math.sin(seconds*5.5)*.7+.65)*.5,left=Math.clamp(1-dip,0,1);return left*left;}
}
