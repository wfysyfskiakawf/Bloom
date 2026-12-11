package dev.bloom;

import com.mojang.blaze3d.platform.InputConstants;
import dev.bloom.mixin.MinecraftInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class AutoClicker {
 private static final int LEFT=InputConstants.MOUSE_BUTTON_LEFT,RIGHT=InputConstants.MOUSE_BUTTON_RIGHT,RELEASE=InputConstants.RELEASE,PRESS=InputConstants.PRESS;
 private static final ScheduledExecutorService TIMER=Executors.newScheduledThreadPool(2,r->{Thread t=new Thread(r,"Bloom-clicker");t.setDaemon(true);return t;});
 private static final Queue<Runnable> TICK_TASKS=new ConcurrentLinkedQueue<>();
 private static volatile boolean leftRunning=false,rightRunning=false;
 private static volatile int leftGeneration=0,rightGeneration=0;
 private AutoClicker(){}
 public static boolean onMouseButton(Minecraft mc,int button,int action){
  if(button==LEFT){
   if(!Settings.enabled)return false;
   if(action==PRESS){if(mc.player==null||mc.gui.screen()!=null)return false;String id=getItemUUID(mc.player.getMainHandItem());if(id==null||!Settings.items.contains(id))return false;leftRunning=true;clicker(false,++leftGeneration);return true;}
   if(action==RELEASE){if(Settings.clickInScreens&&mc.gui.screen()!=null)return false;leftRunning=false;leftGeneration++;} return false;
  }
  if(button==RIGHT){
   if(!Settings.rightEnabled)return false;
   if(action==PRESS){if(mc.player==null||mc.gui.screen()!=null)return false;String id=getItemUUID(mc.player.getMainHandItem());if(id==null||!Settings.rightItems.contains(id))return false;rightRunning=true;clicker(true,++rightGeneration);return true;}
   if(action==RELEASE){if(Settings.clickInScreens&&mc.gui.screen()!=null)return false;rightRunning=false;rightGeneration++;} return false;
  }
  return false;
 }
 private static void clicker(boolean right,int gen){boolean running=right?rightRunning:leftRunning;if(!running||gen!=(right?rightGeneration:leftGeneration))return;TICK_TASKS.add(()->performClick(right));int min=right?Settings.rightMin:Settings.min,max=right?Settings.rightMax:Settings.max;double cps=Math.random()*(Math.max(min,max)-Math.min(min,max))+Math.min(min,max);long delay=(long)(1_000_000_000.0/Math.max(cps,0.01));TIMER.schedule(()->clicker(right,gen),delay,TimeUnit.NANOSECONDS);}
 public static void drainTickTasks(){Runnable r;while((r=TICK_TASKS.poll())!=null)try{r.run();}catch(Exception e){BloomClient.LOGGER.error("autoclick failed",e);}}
 private static void performClick(boolean right){Minecraft mc=Minecraft.getInstance();if(mc.player==null){leftRunning=false;rightRunning=false;return;}if(mc.gui.screen()!=null&&!Settings.clickInScreens)return;MinecraftInvoker inv=(MinecraftInvoker)mc;if(right)inv.rcmac$startUseItem();else inv.lcmac$startAttack();}
 public static String getItemUUID(ItemStack stack){if(stack==null||stack.isEmpty())return null;CustomData data=stack.get(DataComponents.CUSTOM_DATA);if(data==null)return null;String uuid=data.copyTag().getStringOr("uuid","");return uuid.isEmpty()?null:uuid;}
}
