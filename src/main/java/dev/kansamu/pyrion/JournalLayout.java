package dev.kansamu.pyrion;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** Lay out indivisible rows in reading order. Breaks between entries cost less than breaks within them. */
final class JournalLayout {
    interface Ink { void paint(GuiGraphics g,int y); }
    record Run(int height,int gap,int breakCost,String kind,Ink ink) {}
    record Leaf(int begin,int end,int used) {}
    private final List<Run> runs=new ArrayList<>();
    private final List<Leaf> leaves=new ArrayList<>();
    private int room;
    void add(int height,int gap,int before,String kind,Ink ink){runs.add(new Run(height,gap,before,kind,ink));}
    private final Map<Integer,Ink> repeat=new HashMap<>();
    void continuation(Ink ink){repeat.put(runs.size()-1,ink);}
    private Ink carry(int at){
        if(!runs.get(at).kind.equals("line"))return null;
        for(int i=at-1;i>=0;i--)if(repeat.containsKey(i))return repeat.get(i);
        return null;
    }
    int count(){return leaves.size();}
    void fit(int height){
        room=height;
        leaves.clear();
        int n=runs.size();
        if(n==0){leaves.add(new Leaf(0,0,0));return;}
        double[] cost=new double[n+1];
        Leaf[] best=new Leaf[n];
        for(int i=n-1;i>=0;i--){
            int used=carry(i)==null?0:14;
            cost[i]=Double.POSITIVE_INFINITY;
            for(int j=i;j<n;j++){
                Run r=runs.get(j);
                used+=r.height+(j==i?0:r.gap);
                if(used>height)break;
                double empty=(height-used)/(double)height;
                double score=cost[j+1]+160+(j==n-1?50:85)*empty*empty;
                if(j+1<n)score+=runs.get(j+1).breakCost;
                if(score<cost[i]){best[i]=new Leaf(i,j+1,used);cost[i]=score;}
            }
            if (best[i] == null) {
                best[i] = new Leaf(i, i + 1, runs.get(i).height);
                cost[i] = cost[i + 1] + 160;
            }
        }
        for(int i=0;i<n;i=best[i].end)leaves.add(best[i]);
    }
    void draw(GuiGraphics g,int index,int top,int left,int right){
        Leaf p=leaves.get(index);
        int y=top,slack=room-p.used;
        if(leaves.size()>1)y+=Math.clamp(slack/6,0,5);
        int spare=Math.max(0,room-p.used-(y-top));
        if(p.begin<runs.size()&&carry(p.begin)!=null){carry(p.begin).paint(g,y);y+=14;}
        for(int i=p.begin;i<p.end;i++){
            Run r=runs.get(i);
            if(i>p.begin){
                y+=r.gap;
                if(r.gap>4&&leaves.size()>1){int pad=Math.min(5,spare/2);y+=pad;spare-=pad;}
            }
            if(r.kind.equals("line") || r.kind.equals("text"))JournalPaper.row(g,left,right,y+10,false);
            r.ink.paint(g,y);
            y+=r.height;
        }
        if(p.end>p.begin){
            String last=runs.get(p.end-1).kind;
            if(last.equals("line") || last.equals("text") || last.equals("sketch"))
                for(int row=y+10;row<top+room-3;row+=12)JournalPaper.row(g,left,right,row,true);
        }
    }
}
