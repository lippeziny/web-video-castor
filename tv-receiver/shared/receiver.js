(function(){
"use strict";
var $=function(id){return document.getElementById(id);};
var pairScreen=$("pairScreen"),playerScreen=$("playerScreen"),video=$("video"),avObject=$("avplayerObject");
var endpoint="",pin="",lastSession="",lastCommand=0,pollTimer=null,lastStatePost=0,stateText="IDLE";
var savedEndpoint="",avplayActive=false,mediaGeneration=0;
try{savedEndpoint=localStorage.getItem("castor.receiver.endpoint")||"";}catch(e){}
$("endpoint").value=savedEndpoint;

function showToast(message){
  var toast=$("toast");toast.textContent=message;toast.classList.add("show");
  setTimeout(function(){toast.classList.remove("show");},2400);
}
function time(ms){
  var seconds=Math.max(0,Math.floor(ms/1000)),hours=Math.floor(seconds/3600);
  var minutes=Math.floor((seconds%3600)/60),remaining=seconds%60;
  return hours?String(hours)+":"+String(minutes).padStart(2,"0")+":"+String(remaining).padStart(2,"0")
    :String(minutes).padStart(2,"0")+":"+String(remaining).padStart(2,"0");
}
function setStatus(value){$("pairStatus").textContent=value;}
function api(path){return endpoint.replace(/\/+$/,"")+path+"?pin="+encodeURIComponent(pin);}
function hasAvplay(){return !!(window.webapis&&window.webapis.avplay&&avObject);}
function getPositionMs(){
  if(avplayActive){try{return Math.max(0,window.webapis.avplay.getCurrentTime()||0);}catch(e){return 0;}}
  return Math.max(0,(video.currentTime||0)*1000);
}
function getDurationMs(){
  if(avplayActive){try{return Math.max(0,window.webapis.avplay.getDuration()||0);}catch(e){return 0;}}
  return isFinite(video.duration)?Math.max(0,video.duration*1000):0;
}
function postState(){
  if(!endpoint||!pin)return;
  var now=Date.now();if(now-lastStatePost<1100)return;lastStatePost=now;
  var payload={state:stateText,positionMs:Math.round(getPositionMs()),durationMs:Math.round(getDurationMs())};
  fetch(api("/state"),{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(payload),cache:"no-store"}).catch(function(){});
}
function visible(showPlayer){
  pairScreen.classList.toggle("hidden",showPlayer);
  playerScreen.classList.toggle("hidden",!showPlayer);
  if(showPlayer)setTimeout(function(){try{$("playBtn").focus();}catch(e){}},60);
}
function updateTimeline(){
  var pos=getPositionMs(),duration=getDurationMs();
  $("currentTime").textContent=time(pos);
  $("duration").textContent=time(duration);
  $("seek").value=duration?Math.round(pos/duration*1000):0;
}
function report(state){
  stateText=state;
  $("playbackStatus").textContent=state==="PLAYING"?"Reproduzindo":state==="PAUSED"?"Pausado":
    state==="BUFFERING"?"Carregando":state==="STOPPED"?"Parado":state;
  updateTimeline();postState();
}
function closeAvplay(){
  if(!hasAvplay())return;
  try{
    var state=window.webapis.avplay.getState();
    if(state==="PLAYING"||state==="PAUSED"||state==="READY")window.webapis.avplay.stop();
  }catch(e){}
  try{window.webapis.avplay.close();}catch(e){}
  avplayActive=false;avObject.style.display="none";video.style.display="block";
}
function stopMedia(){
  mediaGeneration++;
  if(avplayActive)closeAvplay();
  try{video.pause();video.removeAttribute("src");video.load();}catch(e){}
}
function playHtml5(session,token){
  if(token!==mediaGeneration)return;
  if(avplayActive)closeAvplay();
  video.style.display="block";
  video.pause();video.removeAttribute("src");video.load();
  video.src=session.url;
  video.onloadedmetadata=function(){
    if(token!==mediaGeneration)return;
    if(session.positionMs>0)try{video.currentTime=session.positionMs/1000;}catch(e){}
    video.play().then(function(){report("PLAYING");})
      .catch(function(){report("PAUSED");showToast("Pressione Play no controle da TV.");});
    updateTimeline();
  };
  video.onerror=function(){
    if(token!==mediaGeneration)return;
    report("ERROR");showToast("A TV não conseguiu reproduzir este formato ou endereço.");
  };
  video.load();
}
function playSamsungAvplay(session,token){
  if(!hasAvplay())return false;
  var player=window.webapis.avplay;
  try{
    closeAvplay();
    video.pause();video.removeAttribute("src");video.load();video.style.display="none";
    avObject.style.display="block";
    player.open(session.url);
    player.setListener({
      onbufferingstart:function(){if(token===mediaGeneration)report("BUFFERING");},
      onbufferingcomplete:function(){if(token===mediaGeneration)report("PLAYING");},
      oncurrentplaytime:function(){if(token===mediaGeneration){updateTimeline();postState();}},
      onstreamcompleted:function(){if(token===mediaGeneration)report("ENDED");},
      onerror:function(){
        if(token===mediaGeneration){
          showToast("AVPlay não abriu este formato; tentando o player HTML5.");
          playHtml5(session,token);
        }
      }
    });
    player.setDisplayRect(0,0,1920,1080);
    player.setDisplayMethod("PLAYER_DISPLAY_MODE_LETTER_BOX");
    avplayActive=true;
    player.prepareAsync(function(){
      if(token!==mediaGeneration)return;
      var start=function(){
        try{player.play();report("PLAYING");}
        catch(e){showToast("Falha no AVPlay; tentando o player HTML5.");playHtml5(session,token);}
      };
      if(session.positionMs>0){
        try{player.seekTo(session.positionMs,start,function(){start();});}
        catch(e){start();}
      }else start();
    },function(){
      if(token===mediaGeneration){
        showToast("AVPlay não conseguiu preparar o vídeo; tentando HTML5.");
        playHtml5(session,token);
      }
    });
    return true;
  }catch(e){
    try{player.stop();}catch(ignore){}
    try{player.close();}catch(ignore2){}
    avplayActive=false;avObject.style.display="none";video.style.display="block";
    return false;
  }
}
function playMedia(session){
  if(!session||!session.url)return;
  stopMedia();
  var token=mediaGeneration;
  $("videoTitle").textContent=session.title||"Transmitindo";
  $("mediaType").textContent=(session.type||"VIDEO").toUpperCase()+" · CASTOR";
  visible(true);
  if(playSamsungAvplay(session,token))return;
  playHtml5(session,token);
}
function seekToMs(target){
  var duration=getDurationMs();
  var bounded=Math.max(0,duration?Math.min(target,Math.max(0,duration-500)):target);
  if(avplayActive){
    try{
      window.webapis.avplay.seekTo(bounded,function(){updateTimeline();postState();},
        function(){showToast("A TV não conseguiu avançar até esse ponto.");});
    }catch(e){showToast("Busca indisponível neste vídeo.");}
  }else if(isFinite(video.duration)){
    video.currentTime=Math.max(0,Math.min(video.duration,bounded/1000));
    updateTimeline();postState();
  }
}
function playPlayback(){
  if(avplayActive){
    try{
      var state=window.webapis.avplay.getState();
      if(state==="PAUSED"||state==="READY")window.webapis.avplay.play();
      report("PLAYING");
    }catch(e){showToast("Controle de reprodução indisponível.");}
    return;
  }
  video.play().then(function(){report("PLAYING");}).catch(function(){});
}
function pausePlayback(){
  if(avplayActive){
    try{
      var state=window.webapis.avplay.getState();
      if(state==="PLAYING")window.webapis.avplay.pause();
      report("PAUSED");
    }catch(e){showToast("Controle de reprodução indisponível.");}
    return;
  }
  video.pause();report("PAUSED");
}
function togglePlayback(){
  if(avplayActive){
    try{
      var state=window.webapis.avplay.getState();
      if(state==="PAUSED"||state==="READY")playPlayback();
      else pausePlayback();
    }catch(e){showToast("Controle de reprodução indisponível.");}
    return;
  }
  if(video.paused)playPlayback();else pausePlayback();
}
function handleCommand(session){
  if(!session||session.commandSeq===lastCommand)return;
  lastCommand=session.commandSeq;
  var command=session.command;
  if(command==="load")playMedia(session);
  else if(command==="play"){
    if(avplayActive){try{window.webapis.avplay.play();report("PLAYING");}catch(e){}}
    else video.play().then(function(){report("PLAYING");}).catch(function(){});
  }else if(command==="pause"){
    if(avplayActive){try{window.webapis.avplay.pause();report("PAUSED");}catch(e){}}
    else{video.pause();report("PAUSED");}
  }else if(command==="seek")seekToMs(session.commandPositionMs||0);
  else if(command==="stop"){
    stopMedia();report("STOPPED");visible(false);
    showToast("Transmissão encerrada pelo celular.");
  }
}
function poll(){
  if(!endpoint||!pin)return;
  fetch(api("/session"),{cache:"no-store"}).then(function(response){
    if(response.status===403)throw new Error("PIN inválido");
    if(!response.ok)throw new Error("HTTP "+response.status);
    return response.json();
  }).then(function(session){
    if(session.sessionId&&session.sessionId!==lastSession){
      lastSession=session.sessionId;lastCommand=0;
    }
    if(session.commandSeq!==lastCommand)handleCommand(session);
  }).catch(function(error){
    if(error.message==="PIN inválido"){
      setStatus("PIN inválido. Confira o código exibido no celular.");
      disconnect(false);return;
    }
    if(playerScreen.classList.contains("hidden"))setStatus("Não foi possível alcançar o celular. Verifique IP, PIN e Wi-Fi.");
    else showToast("Conexão perdida. Tentando reconectar…");
  }).then(function(){
    if(endpoint&&pin)pollTimer=setTimeout(poll,900);
  });
}
function connect(){
  endpoint=$("endpoint").value.trim().replace(/\/+$/,"");
  pin=$("pin").value.replace(/\D/g,"").slice(0,6);
  if(!/^https?:\/\//i.test(endpoint)){
    setStatus("Informe o endereço completo, começando com http://");$("endpoint").focus();return;
  }
  if(pin.length!==6){setStatus("Digite os seis números do PIN.");$("pin").focus();return;}
  try{localStorage.setItem("castor.receiver.endpoint",endpoint);}catch(e){}
  setStatus("Conectando ao celular…");
  fetch(api("/session"),{cache:"no-store"}).then(function(response){
    if(!response.ok)throw new Error(response.status===403?"PIN inválido":"Celular não encontrado");
    return response.json();
  }).then(function(session){
    lastSession=session.sessionId||"";
    lastCommand=0;
    setStatus("Conectado. Aguardando vídeo…");
    if(session.commandSeq!==undefined)handleCommand(session);
    poll();
  }).catch(function(error){
    setStatus(error.message+". Confira se os dois aparelhos estão na mesma rede.");
  });
}
function disconnect(clear){
  if(pollTimer)clearTimeout(pollTimer);pollTimer=null;
  stopMedia();endpoint="";pin="";lastSession="";lastCommand=0;visible(false);
  if(clear!==false){$("pin").value="";setStatus("Desconectado.");}
}
function seekBy(seconds){var duration=getDurationMs();if(!duration)return;seekToMs(getPositionMs()+seconds*1000);}

$("connectBtn").addEventListener("click",connect);
$("disconnectBtn").addEventListener("click",function(){disconnect(true);});
$("pairAgainBtn").addEventListener("click",function(){disconnect(true);});
$("playBtn").addEventListener("click",togglePlayback);
$("backBtn").addEventListener("click",function(){seekBy(-10);});
$("forwardBtn").addEventListener("click",function(){seekBy(10);});
$("seek").addEventListener("input",function(){
  var duration=getDurationMs();if(duration)seekToMs(duration*(Number(this.value)/1000));
});
["play","pause","playing","waiting","seeked","timeupdate","durationchange","ended"].forEach(function(name){
  video.addEventListener(name,function(){
    if(avplayActive)return;
    updateTimeline();
    if(name==="playing")report("PLAYING");
    else if(name==="pause"&&video.currentTime>0)report("PAUSED");
    else if(name==="waiting")report("BUFFERING");
    else if(name==="ended")report("ENDED");
    else if(name==="timeupdate")postState();
  });
});
document.addEventListener("keydown",function(event){
  var key=event.key,code=event.keyCode;
  if(key===" "||key==="MediaPlayPause"||code===179){
    event.preventDefault();togglePlayback();
  }else if(key==="MediaPlay"||code===415){
    event.preventDefault();playPlayback();
  }else if(key==="MediaPause"||code===19){
    event.preventDefault();pausePlayback();
  }else if(key==="ArrowLeft"||key==="MediaRewind"||code===412){
    event.preventDefault();seekBy(-10);
  }else if(key==="ArrowRight"||key==="MediaFastForward"||code===417){
    event.preventDefault();seekBy(10);
  }else if(key==="Escape"||key==="Backspace"||code===10009||code===461){
    if(!pairScreen.classList.contains("hidden"))return;
    event.preventDefault();disconnect(true);
  }
});
try{
  if(window.tizen&&window.tizen.tvinputdevice){
    ["MediaPlayPause","MediaPlay","MediaPause","MediaStop","MediaFastForward","MediaRewind"].forEach(function(name){
      try{window.tizen.tvinputdevice.registerKey(name);}catch(e){}
    });
  }
}catch(e){}
video.addEventListener("click",togglePlayback);
try{$("endpoint").focus();}catch(e){}
$("endpoint").addEventListener("keydown",function(event){if(event.key==="Enter")$("pin").focus();});
$("pin").addEventListener("keydown",function(event){if(event.key==="Enter")connect();});
visible(false);
})();