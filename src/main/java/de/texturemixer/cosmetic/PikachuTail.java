package de.texturemixer.cosmetic;

import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import org.joml.Vector3f;

/** Extruded lightning outline; triangles preserve the concave zig-zag silhouette. */
final class PikachuTail {
 private static final float[][] POINTS={{0,0},{1.1f,0},{2.3f,-2.5f},{.8f,-3},{3.1f,-5},{1.6f,-5.8f},{5.4f,-9.2f},{7.6f,-7},{4.1f,-4},{5.4f,-3.4f},{2.4f,-1.4f},{1.1f,.4f}};
 static ModelPart install(ModelPart root){
  ModelPart body=root.getChild("body"),oldTail=body.getChild("tail");
  List<ModelPart.Cube> cubes=new ArrayList<>();
  oldTail.visit(new com.mojang.blaze3d.vertex.PoseStack(),(pose,path,index,cube)->{if(path.isEmpty())cubes.add(cube);});
  cubes.addAll(mesh());
  ModelPart tail=new ModelPart(cubes,Map.of());
  tail.setInitialPose(oldTail.getInitialPose());tail.loadPose(oldTail.getInitialPose());
  Map<String,ModelPart> children=new LinkedHashMap<>();
  for(String name:new String[]{"belly","foot-1","foot1","arm-1","arm1","head"})children.put(name,body.getChild(name));
  children.put("tail",tail);
  List<ModelPart.Cube> bodyCubes=new ArrayList<>();
  body.visit(new com.mojang.blaze3d.vertex.PoseStack(),(pose,path,index,cube)->{if(path.isEmpty())bodyCubes.add(cube);});
  ModelPart replacement=new ModelPart(bodyCubes,children);
  replacement.setInitialPose(body.getInitialPose());replacement.loadPose(body.getInitialPose());
  return new ModelPart(List.of(),Map.of("body",replacement));
 }
 private static List<ModelPart.Cube> mesh(){
  List<ModelPart.Polygon> faces=new ArrayList<>();
  List<Integer> remaining=new ArrayList<>();float area=0;
  for(int i=0;i<POINTS.length;i++){remaining.add(i);float[] a=POINTS[i],b=POINTS[(i+1)%POINTS.length];area+=a[0]*b[1]-b[0]*a[1];}
  float sign=Math.signum(area);
  while(remaining.size()>3){
   boolean clipped=false;
   for(int i=0;i<remaining.size();i++){
    int ia=remaining.get((i+remaining.size()-1)%remaining.size()),ib=remaining.get(i),ic=remaining.get((i+1)%remaining.size());
    float[] a=POINTS[ia],b=POINTS[ib],c=POINTS[ic];
    if(cross(a,b,c)*sign<=.00001f)continue;
    boolean inside=false;
    for(int j:remaining)if(j!=ia&&j!=ib&&j!=ic){float[] p=POINTS[j];if(cross(a,b,p)*sign>=0&&cross(b,c,p)*sign>=0&&cross(c,a,p)*sign>=0){inside=true;break;}}
    if(inside)continue;
    triangle(faces,a,b,c);remaining.remove(i);clipped=true;break;
   }
   if(!clipped)throw new IllegalStateException("Invalid lightning outline");
  }
  triangle(faces,POINTS[remaining.get(0)],POINTS[remaining.get(1)],POINTS[remaining.get(2)]);
  for(int i=0;i<POINTS.length;i++){
   float[] a=POINTS[i],b=POINTS[(i+1)%POINTS.length];
   Vector3f normal=new Vector3f(b[1]-a[1],a[0]-b[0],0).normalize();
   faces.add(new ModelPart.Polygon(new ModelPart.Vertex[]{v(a,-.45f),v(b,-.45f),v(b,.45f),v(a,.45f)},normal));
  }
  List<ModelPart.Cube> result=new ArrayList<>();
  for(int i=0;i<faces.size();i+=6){
   TailCube cube=new TailCube();
   for(int j=0;j<6;j++)cube.polygons[j]=faces.get(Math.min(i+j,faces.size()-1));
   result.add(cube);
  }
  return result;
 }
 private static float cross(float[] a,float[] b,float[] c){return (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]);}
 private static void triangle(List<ModelPart.Polygon> out,float[] a,float[] b,float[] c){
  out.add(new ModelPart.Polygon(new ModelPart.Vertex[]{v(a,-.45f),v(b,-.45f),v(c,-.45f),v(c,-.45f)},new Vector3f(0,0,-1)));
  out.add(new ModelPart.Polygon(new ModelPart.Vertex[]{v(c,.45f),v(b,.45f),v(a,.45f),v(a,.45f)},new Vector3f(0,0,1)));
 }
 private static ModelPart.Vertex v(float[] p,float z){return new ModelPart.Vertex(p[0],p[1],z, (p[0]+8)/64f,(-p[1]+2)/320f);}
 private static final class TailCube extends ModelPart.Cube{
  TailCube(){super(0,0,0,0,0,1,1,1,0,0,0,false,64,320,EnumSet.allOf(Direction.class));}
  // Emit the authored outline explicitly, including when Sodium is installed.
  @Override public void compile(com.mojang.blaze3d.vertex.PoseStack.Pose pose,com.mojang.blaze3d.vertex.VertexConsumer consumer,int light,int overlay,int color){
   Vector3f normal=new Vector3f(),position=new Vector3f();
   for(ModelPart.Polygon polygon:polygons){
    pose.transformNormal(polygon.normal(),normal);
    for(ModelPart.Vertex vertex:polygon.vertices()){
     pose.pose().transformPosition(vertex.worldX(),vertex.worldY(),vertex.worldZ(),position);
     consumer.addVertex(position.x,position.y,position.z,color,vertex.u(),vertex.v(),overlay,light,normal.x,normal.y,normal.z);
    }
   }
  }
 }
}
