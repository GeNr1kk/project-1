package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

final class Craft {
    enum School {
        MILL(Profession.MILLER,"grindstone","Точило"),
        KITCHEN(Profession.COOK,"smoker","Коптильня"),
        FORGE(Profession.SMITH,"blast_furnace","Плавильная печь"),
        JOINERY(Profession.CARPENTER,"crafting_table","Верстак"),
        LEATHER(Profession.SADDLER,"cauldron","Котёл"),
        STONE(Profession.MASON,"stonecutter","Камнерез");
        final Profession job;
        final String block,label;
        School(Profession job,String block,String label){this.job=job;this.block="minecraft:"+block;this.label=label;}
    }
    record Part(String item,String name,int count){}
    static Part part(String id,String label,int count){return new Part("minecraft:"+id,label,count);}
    static Part goods(Good g,int count){return new Part(g.item,g.label,count);}
    enum Recipe {
        FLOUR(School.MILL,0,"Помол зерна",goods(Good.FLOUR,3),goods(Good.GRAIN,3)),
        SUGAR(School.MILL,1,"Тростниковый сахар",part("sugar","сахар",5),part("sugar_cane","тростник",4)),
        FINE(School.MILL,2,"Тонкий помол",goods(Good.FLOUR,8),goods(Good.GRAIN,6)),
        BREAD(School.KITCHEN,0,"Дорожный хлеб",goods(Good.BREAD,2),goods(Good.FLOUR,2),part("coal","уголь",1)),
        FISH(School.KITCHEN,1,"Копчёная треска",part("cooked_cod","готовая треска",4),goods(Good.FISH,4),part("coal","уголь",1)),
        PIE(School.KITCHEN,2,"Пироги к ярмарке",part("pumpkin_pie","пирог",3),part("pumpkin","тыква",2),part("sugar","сахар",2),goods(Good.FLOUR,2)),
        IRON(School.FORGE,0,"Плавка железа",goods(Good.TOOLS,3),goods(Good.ORE,3),part("coal","уголь",1)),
        CHAIN(School.FORGE,1,"Звенья цепи",part("chain","цепь",4),goods(Good.TOOLS,4)),
        MAIL(School.FORGE,2,"Кольчуга дозора",part("chainmail_chestplate","кольчуга",1),part("chain","цепь",4),goods(Good.LEATHER,2)),
        BOARDS(School.JOINERY,0,"Распил дуба",part("oak_planks","доски",9),goods(Good.WOOD,2)),
        BARREL(School.JOINERY,1,"Бочарное дело",part("barrel","бочка",2),part("oak_planks","доски",12)),
        BOW(School.JOINERY,2,"Арбалет заставы",part("crossbow","арбалет",1),part("oak_planks","доски",4),goods(Good.TOOLS,3),part("string","нить",2)),
        HIDE(School.LEATHER,0,"Выделка шкур",goods(Good.LEATHER,2),part("rabbit_hide","шкурка кролика",6)),
        BOOTS(School.LEATHER,1,"Сапоги гонца",part("leather_boots","сапоги",1),goods(Good.LEATHER,3)),
        SADDLE(School.LEATHER,2,"Седло всадника",part("saddle","седло",1),goods(Good.LEATHER,5),goods(Good.TOOLS,2),part("string","нить",2)),
        CUT(School.STONE,0,"Кладка стены",part("cobblestone_wall","ограда",7),goods(Good.STONE,6)),
        BRICK(School.STONE,1,"Тёсаный камень",part("stone_bricks","кирпичи",9),part("stone","камень",8)),
        ARCH(School.STONE,2,"Резьба для арки",part("chiseled_stone_bricks","резной камень",6),part("stone_bricks","кирпичи",5)),
        RATION(School.MILL,2,"Походный паёк",goods(Good.BREAD,5),goods(Good.FLOUR,4),part("sugar","сахар",1),part("coal","уголь",1)),
        FEAST(School.KITCHEN,2,"Пряное печенье",part("cookie","печенье",12),goods(Good.FLOUR,2),part("sugar","сахар",1),part("cocoa_beans","какао",1)),
        SHIELD(School.FORGE,2,"Щит дружины",part("shield","щит",1),part("oak_planks","доски",5),goods(Good.TOOLS,1),goods(Good.LEATHER,1)),
        LECTERN(School.JOINERY,2,"Кафедра писца",part("lectern","кафедра",1),part("oak_planks","доски",6),part("book","книга",3)),
        HARNESS(School.LEATHER,2,"Попона Рохана",part("leather_horse_armor","конская броня",1),goods(Good.LEATHER,6),part("chain","цепь",1)),
        HEARTH(School.STONE,2,"Горн кузнеца",part("blast_furnace","плавильная печь",1),goods(Good.TOOLS,5),part("stone_bricks","кирпичи",4),part("furnace","печь",1));
        final School school;
        final int rank;
        final String title;
        final Part product;
        final List<Part> materials;
        Recipe(School s,int r,String title,Part out,Part... inputs){
            school=s;rank=r;this.title=title;product=out;materials=List.of(inputs);
        }
        Good stock(){
            for(var g:Good.values())if(g.item.equals(product.item))return g;
            return null;
        }
    }
    record Lot(Recipe recipe,int x,int y,int z,long ready,int grade){
        int amount(){return recipe.product.count+(grade==2&&recipe.product.count>1?1:0);}
    }
    static final String[] quality={"Обычное","Добротное","Мастерское"};
    static final String[] ranks={"Ученик","Подмастерье","Мастер"};
    static class Journal {
        Map<School,String> styles=new EnumMap<>(School.class);
        Cellar cellar=new Cellar();
        String style(School s){return styles.getOrDefault(s,"Без школы");}
        void choose(School s,String style){
            require(rank(s)==2,"Требуется мастер.");
            require(style.equals("Артель")||style.equals("Золотые руки"),"Неизвестная школа.");
            require(queue.stream().noneMatch(lot->lot.recipe.school==s),"Сначала заберите партии.");
            styles.put(s,style);
        }
        int grade(School s){return style(s).equals("Золотые руки")?2:rank(s)>0?1:0;}
        List<Lot> queue=new ArrayList<>();
        Map<School,Integer> progress=new EnumMap<>(School.class);
        int made(School s){return progress.getOrDefault(s,0);}
        int rank(School s){return made(s)>=8?2:made(s)>=3?1:0;}
        int seconds(Recipe r){return (10+5*r.rank)*(style(r.school).equals("Артель")?6:10-rank(r.school))/10;}
        Lot plan(Recipe r,int x,int y,int z,long now){
            require(queue.size()<3,"Очередь заполнена.");
            require(rank(r.school)>=r.rank,"Требуется звание · "+ranks[r.rank]);
            long start=queue.isEmpty()?now:Math.max(now,queue.getLast().ready);
            return new Lot(r,x,y,z,start+20L*seconds(r),grade(r.school));
        }
        void collect(Lot lot,long now){
            require(!queue.isEmpty()&&queue.getFirst().equals(lot),"Эта партия уже выдана.");
            require(now>=lot.ready,"Работа ещё не закончена.");
            queue.removeFirst();progress.merge(lot.recipe.school,1,Integer::sum);
        }
        int price(Lot lot,Town town){
            Good g=lot.recipe.stock();
            if(g==null||town==null||town.get(g)>=40)return 0;
            // Reward scarce products smoothly, taper bulk deliveries as stock fills up.
            int total=0;
            for(int i=0;i<lot.amount();i++){
                int demand=Math.clamp(2*(20-town.get(g)-i),-20,30);
                total+=g.base*(100+demand+lot.grade*10);
            }
            int pay=total/100;
            if(town.external&&!town.fixedCity&&town.treasury-pay<town.estate.marketReserve())return 0;
            return pay;
        }
        int sell(Lot lot,long now,Town town,Citizen c){
            int pay=price(lot,town);
            require(pay>0&&town.treasury>=pay,"Город не может принять партию.");
            require(c.coins<=Integer.MAX_VALUE-pay,"Кошелёк полон.");
            collect(lot,now);
            town.add(lot.recipe.stock(),lot.amount());town.treasury-=pay;c.coins+=pay;c.credit(town,1);
            return pay;
        }
    }
}
