package ua.kpi.hrabenko.b3;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import ua.kpi.hrabenko.b3.model.*;
import ua.kpi.hrabenko.b3.petri.*;

public final class NetExport {
    private static final List<String> ARC_KINDS =
            List.of("input", "read", "output", "start_output", "inhibitor");

    private static List<List<Arc>> arcs(Transition t) {
        return List.of(t.inputs(),t.reads(),t.outputs(),t.startOutputs(),t.inhibitors());
    }
    public static void main(String[] args)throws Exception {
        Files.createDirectories(Path.of("diagrams"));
        SimulationModel model=new SimulationModel(Configuration.baseline(20),42,0);
        StringBuilder table=new StringBuilder("object,transition,priority,delay_mean,delay_spread,arc_kind,place,weight,initial_marking\n");
        for(int i=0;i<model.objects.size();i++){
            PetriObject o=model.objects.get(i);
            dot("O"+i,o,o.transitions());
            for(Transition t:o.transitions())for(int k=0;k<ARC_KINDS.size();k++){
                for(Arc a:arcs(t).get(k))table.append(String.format(Locale.ROOT,"%s,%s,%d,%.6f,%.6f,%s,%s,%d,%d%n",o.name(),t.name(),t.priority(),t.delay().center(),t.delay().spread(),ARC_KINDS.get(k),a.place().name(),a.weight(),a.place().marking()));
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
        for(Transition t:transitions)for(List<Arc> group:arcs(t))for(Arc a:group)included.add(a.place());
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
            for(int k=0;k<ARC_KINDS.size();k++)for(Arc a:arcs(t).get(k)){
                boolean output = k == 2 || k == 3;
                String from=output?id:ids.get(a.place()),to=output?ids.get(a.place()):id;
                String appearance = switch (k) {
                    case 1 -> "style=dashed,";
                    case 3 -> "color=blue,";
                    case 4 -> "style=dotted,arrowhead=odot,";
                    default -> "";
                };
                String label = k == 3 ? "start" : a.weight()==1 ? "" : Integer.toString(a.weight());
                s.append(from+" -> "+to+" ["+appearance+"label=\""+label+"\"];\n");
            }
        }
        Files.writeString(Path.of("diagrams/"+file+".dot"),s.append("}\n"),StandardCharsets.UTF_8);
    }
}
