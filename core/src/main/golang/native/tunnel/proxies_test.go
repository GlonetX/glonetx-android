package tunnel

import (
	"cfa/native/common"
	"github.com/metacubex/mihomo/config"
	C "github.com/metacubex/mihomo/constant"
	_ "github.com/metacubex/mihomo/hub/executor"
	"github.com/metacubex/mihomo/tunnel"
	"testing"
	"time"
)

func TestLatestDelay(t *testing.T) {
	states := map[string]C.ProxyState{"pending": {}}
	if latestDelay(states) != 0xffff {
		t.Fatal("missing history must be untested")
	}
	states["first"] = C.ProxyState{Alive: true, History: []C.DelayHistory{{Time: time.Unix(1, 0), Delay: 33}}}
	if latestDelay(states) != 33 {
		t.Fatal("success")
	}
	states["second"] = C.ProxyState{History: []C.DelayHistory{{Time: time.Unix(2, 0)}}}
	if latestDelay(states) != -1 {
		t.Fatal("latest failure was ignored")
	}
	states["first"] = C.ProxyState{Alive: true, History: []C.DelayHistory{{Time: time.Unix(3, 0), Delay: 19}}}
	if latestDelay(states) != 19 {
		t.Fatal("recovery")
	}
}

func TestURIOnlySubscriptionGroup(t *testing.T) {
	raw, err := common.UnmarshalProfile([]byte("trojan://secret@example.org:443#Example"))
	if err != nil {
		t.Fatal(err)
	}
	parsed, err := config.ParseRawConfig(raw)
	if err != nil {
		t.Fatal(err)
	}
	prev, providers := tunnel.UpdateProxies(parsed.Proxies, parsed.Providers)
	defer tunnel.UpdateProxies(prev, providers)
	defer tunnel.SetMode(tunnel.Mode())
	for _, mode := range []tunnel.TunnelMode{tunnel.Rule, tunnel.Global} {
		tunnel.SetMode(mode)
		groups := QueryProxyGroupNames(true)
		if len(groups) != 1 || groups[0] != "GLOBAL" {
			t.Fatalf("unexpected groups in %v mode: %v", mode, groups)
		}
		group := QueryProxyGroup(groups[0], Default, nil)
		if len(group.Proxies) != 2 || group.Proxies[0].Name != "Example" {
			t.Fatal("missing subscription node")
		}
	}
	tunnel.SetMode(tunnel.Direct)
	if len(QueryProxyGroupNames(false)) != 0 {
		t.Fatal("direct mode should not show groups")
	}
}
