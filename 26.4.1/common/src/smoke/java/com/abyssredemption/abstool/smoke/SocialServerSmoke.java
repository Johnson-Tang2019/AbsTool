package com.abyssredemption.abstool.smoke;

import com.mojang.blaze3d.platform.InputConstants;
import com.abyssredemption.abstool.client.serverstats.*;
import com.abyssredemption.abstool.client.serverstats.gui.ServerStatsEntry;
import com.abyssredemption.abstool.client.serverstats.social.*;
import java.util.function.Function;
import me.shedaniel.clothconfig2.gui.AbstractConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

/** Real cross-loader packets and screen clicks against an isolated, synthetic-history local server. */
public final class SocialServerSmoke {
    private int ticks,stage,last,layout;
    private final String address=System.getProperty("abstool.socialServer","127.0.0.1:25574");
    private final String loader=System.getProperty("abstool.socialLoader","unknown");
    private final int[][] sizes={{854,480,1},{854,480,2},{1280,720,2},{1920,1080,3}};
    public void tick(Minecraft client,Function<Screen,Screen> factory) {
        if(!client.isGameLoadFinished() || client.gui.overlay()!=null) return; ticks++;
        if(ticks-last<15) return;
        switch(stage) {
            case 0 -> { require(address.startsWith("127.0.0.1:"),"Fixture may connect only to localhost"); connect(client); advance(); }
            case 1 -> {
                if(ServerStatsClient.state().availability()!=ServerStatsAvailability.READY || client.level==null || client.gui.screen()!=null) break;
                require(SocialLeaderboardClient.supported(),"Social capability missing after real handshake");
                client.gui.setScreen(factory.apply(null)); advance();
            }
            case 2 -> { click(client.gui.screen(),"text.abstool.serverstats.category"); advance(); }
            case 3 -> {
                var settings=(AbstractConfigScreen)client.gui.screen();
                var entry=settings.getCategorizedEntries().values().stream().flatMap(java.util.Collection::stream).filter(e->e instanceof ServerStatsEntry).map(e->(ServerStatsEntry)e).findFirst().orElseThrow();
                var button=entry.children().stream().filter(e->e instanceof AbstractWidget widget && widget.getMessage().equals(Component.translatable("abstool.social.title"))).map(e->(AbstractWidget)e).findFirst().orElseThrow();
                require(button.active,"Social entry disabled on supported server"); click(button); advance();
            }
            case 4 -> { if(!ready(0,1)) break; require(client.gui.screen() instanceof SocialLeaderboardScreen,"Fun entry did not open screen"); screenshot(client,"pigeon"); click(client.gui.screen(),"abstool.social.next"); advance(); }
            case 5 -> { if(!ready(0,2)) break; click(client.gui.screen(),"abstool.social.filter.1"); advance(); }
            case 6 -> { if(!ready(1,1)) break; require(SocialLeaderboardClient.state().page(1,1).entries().stream().allMatch(e->e.subtype()==1),"Absent filter mismatch"); click(client.gui.screen(),"abstool.social.filter.2"); advance(); }
            case 7 -> { if(!ready(2,1)) break; require(SocialLeaderboardClient.state().page(2,1).entries().getFirst().subtype()==2,"Flash filter mismatch"); click(client.gui.screen(),"abstool.social.street"); advance(); }
            case 8 -> {
                if(!ready(3,1)) break; var entry=SocialLeaderboardClient.state().page(3,1).entries().getFirst(); require(entry.score()==56 && entry.onFootDistanceCm()==500000,"Street metrics differ across wire");
                screenshot(client,"street");
                var button=client.gui.screen().children().stream().filter(e->e instanceof AbstractWidget widget && widget.isVisible() && widget.getMessage().getString().startsWith("#1 ")).map(e->(AbstractWidget)e).findFirst().orElseThrow();
                click(button); advance();
            }
            case 9 -> { screenshot(client,"details"); click(client.gui.screen(),"abstool.social.back"); advance(); }
            case 10 -> {
                if(layout>=sizes.length) { client.disconnectFromWorld(Component.literal("Social test reconnect")); stage=12; last=ticks; break; }
                int[] size=sizes[layout++]; client.getWindow().setWindowed(size[0],size[1]); client.options.guiScale().set(size[2]); client.resizeGui(); stage=11; last=ticks;
            }
            case 11 -> {
                var screen=client.gui.screen(); var widgets=screen.children().stream().filter(e->e instanceof AbstractWidget widget && widget.isVisible()).map(e->(AbstractWidget)e).toList();
                for(var widget:widgets) require(widget.getX()>=0 && widget.getY()>=0 && widget.getX()+widget.getWidth()<=screen.width && widget.getY()+widget.getHeight()<=screen.height,"Social widget outside scaled viewport");
                for(int i=0;i<widgets.size();i++) for(int j=i+1;j<widgets.size();j++) {
                    var a=widgets.get(i); var b=widgets.get(j);
                    require(!(a.getX()<b.getX()+b.getWidth() && b.getX()<a.getX()+a.getWidth() && a.getY()<b.getY()+b.getHeight() && b.getY()<a.getY()+a.getHeight()),"Social widgets overlap");
                }
                screenshot(client,"layout-"+layout); stage=10; last=ticks;
            }
            case 12 -> {
                if(client.getConnection()!=null) break;
                require(!SocialLeaderboardClient.supported() && SocialLeaderboardClient.state().page(3,1)==null,"Previous server state leaked after disconnect");
                connect(client); advance();
            }
            case 13 -> {
                if(!SocialLeaderboardClient.supported() || client.level==null || client.gui.screen()!=null) break;
                require(SocialLeaderboardClient.state().page(0,1)==null,"Stale page survived reconnect");
                client.gui.setScreen(new SocialLeaderboardScreen(null)); advance();
            }
            case 14 -> {
                if(!ready(0,1)) break;
                client.getConnection().sendCommand("absserver socialtest done "+loader);
                LoggerFactory.getLogger("abstool-smoke").info("ABSTOOL_SOCIAL_CLIENT_PASS: {} -> {}, real capability negotiation, four boards, pagination, details, four layouts and reconnect isolation",loader,address);
                advance();
            }
            case 15 -> client.stop();
            default -> { }
        }
        if(ticks>3000) throw new AssertionError("Social network/UI smoke timed out: stage="+stage+" availability="+ServerStatsClient.state().availability()+" error="+SocialLeaderboardClient.state().error(0,1));
    }
    private void advance() { stage++; last=ticks; }
    private void connect(Minecraft client) { ConnectScreen.startConnecting(client.gui.screen(),client,ServerAddress.parseString(address),new ServerData("Isolated social fixture",address,ServerData.Type.OTHER),false,null); }
    private static boolean ready(int board,int page) { var data=SocialLeaderboardClient.state().page(board,page); return data!=null && !data.entries().isEmpty(); }
    private static void click(Screen screen,String key) {
        var widget=screen.children().stream().filter(e->e instanceof AbstractWidget w && w.isVisible() && w.getMessage().equals(Component.translatable(key))).map(e->(AbstractWidget)e).findFirst().orElseThrow(); click(widget);
    }
    private static void click(AbstractWidget widget) {
        var event=new MouseButtonEvent(widget.getX()+widget.getWidth()/2.0,widget.getY()+widget.getHeight()/2.0,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
        require(widget.mouseClicked(event,false),"Button rejected click: "+widget.getMessage().getString()); widget.mouseReleased(event);
    }
    private void screenshot(Minecraft client,String suffix) {
        Screenshot.grab(client.gameDirectory,"social-"+loader+"-"+address.substring(address.lastIndexOf(':')+1)+"-"+suffix+".png",client.gameRenderer.mainRenderTarget(),1,message->{});
    }
    private static void require(boolean value,String message) { if(!value) throw new AssertionError(message); }
}
