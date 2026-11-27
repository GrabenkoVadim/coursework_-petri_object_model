package ua.kpi.hrabenko.b3;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import ua.kpi.hrabenko.b3.model.*;
import ua.kpi.hrabenko.b3.petri.*;

public final class NetExport {
    public static void main(String[] args)throws Exception {
        Files.createDirectories(Path.of("diagrams"));
        SimulationModel model=new SimulationModel(Configuration.baseline(20),42,0);
        StringBuilder table=new StringBuilder("object,transition,priority,delay_mean,delay_spread,arc_kind,place,weight,initial_marking\n");
        for(int i=0;i<model.objects.size();i++){
            PetriObject o=model.objects.get(i);
            dot("O"+i,o,o.transitions());
            for(Transition t:o.transitions())for(int k=0;k<3;k++){
                List<Arc> arcs=List.of(t.inputs(),t.reads(),t.outputs()).get(k);
                for(Arc a:arcs)table.append(String.format(Locale.ROOT,"%s,%s,%d,%.6f,%.6f,%s,%s,%d,%d%n",o.name(),t.name(),t.priority(),t.delay().center(),t.delay().spread(),List.of("input","read","output").get(k),a.place().name(),a.weight(),a.place().marking()));
            }
        }
        PetriObject b=model.nodeB.object();
        dot("B-admission",b,b.transitions().stream().filter(t->t.name().startsWith("Admit")||t.name().startsWith("Reject")).toList());
        dot("B-reserve",b,b.transitions().stream().filter(t->t.name().endsWith("reserve")).toList());
        dot("B-BC1",b,b.transitions().stream().filter(t->t.name().endsWith("BC1")&&!t.name().startsWith("Admit")&&!t.name().startsWith("Reject")).toList());
        dot("B-BC2",b,b.transitions().stream().filter(t->t.name().endsWith("BC2")&&!t.name().startsWith("Admit")&&!t.name().startsWith("Reject")).toList());
        Files.writeString(Path.of("results/net-structure.csv"),table,StandardCharsets.UTF_8);
    }
    private static void dot(String file,PetriObject object,List<Transition> transitions)throws Exception {
        StringBuilder s=new StringBuilder("digraph G { graph [rankdir=LR,splines=line,bgcolor=white,nodesep=0.5,ranksep=0.75,pad=0.25]; node [fontname=\"DejaVu Sans\",fontsize=13,color=black]; edge [fontname=\"DejaVu Sans\",fontsize=12,arrowsize=0.8];\n");
        Set<Place> included=Collections.newSetFromMap(new IdentityHashMap<>());
        for(Transition t:transitions)for(List<Arc> arcs:List.of(t.inputs(),t.reads(),t.outputs()))for(Arc a:arcs)included.add(a.place());
        Map<Place,String> ids=new IdentityHashMap<>();
        for(int i=0;i<object.places().size();i++){
            Place p=object.places().get(i);if(!included.contains(p))continue;
            String id="P"+i;ids.put(p,id);
            s.append(id+" [shape=circle,fixedsize=true,width=0.5,label=\""+p.marking()+"\",xlabel=\""+p.name()+"\"];\n");
        }
        for(int i=0;i<transitions.size();i++){
            Transition t=transitions.get(i);String id="T"+i;
            String delay=t.delay().spread()==0?Double.toString(t.delay().center()):"U["+(t.delay().center()-t.delay().spread())+","+(t.delay().center()+t.delay().spread())+"]";
            s.append(id+" [shape=box,fixedsize=true,width=0.15,height=0.6,label=\"\",xlabel=\""+t.name()+"\\nd="+delay+"\\npriority="+t.priority()+"\"];\n");
            for(int k=0;k<3;k++)for(Arc a:List.of(t.inputs(),t.reads(),t.outputs()).get(k)){
                String from=k==2?id:ids.get(a.place()),to=k==2?ids.get(a.place()):id;
                s.append(from+" -> "+to+" ["+(k==1?"style=dashed,":"")+"label=\""+(a.weight()==1?"":a.weight())+"\"];\n");
            }
        }
        Files.writeString(Path.of("diagrams/"+file+".dot"),s.append("}\n"),StandardCharsets.UTF_8);
    }
}
