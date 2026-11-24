import{m as H,o as x,f as w,A as W,w as X,h as n,E as L,s as u,D as d,l as Y,O as Z,a as C,e as k,U as R}from"./vendor-DN-FZYwn.js";import{B as _,L as ee,f as te,C as p,u as ae,w as v,M as oe,N as ne,b as re}from"./index-F23_ayN1.js";import{s as b}from"./index-BRzIeysF.js";import{i as ie}from"./admin-CNXmcL9I.js";var se=`
    .p-textarea {
        font-family: inherit;
        font-feature-settings: inherit;
        font-size: 1rem;
        color: dt('textarea.color');
        background: dt('textarea.background');
        padding-block: dt('textarea.padding.y');
        padding-inline: dt('textarea.padding.x');
        border: 1px solid dt('textarea.border.color');
        transition:
            background dt('textarea.transition.duration'),
            color dt('textarea.transition.duration'),
            border-color dt('textarea.transition.duration'),
            outline-color dt('textarea.transition.duration'),
            box-shadow dt('textarea.transition.duration');
        appearance: none;
        border-radius: dt('textarea.border.radius');
        outline-color: transparent;
        box-shadow: dt('textarea.shadow');
    }

    .p-textarea:enabled:hover {
        border-color: dt('textarea.hover.border.color');
    }

    .p-textarea:enabled:focus {
        border-color: dt('textarea.focus.border.color');
        box-shadow: dt('textarea.focus.ring.shadow');
        outline: dt('textarea.focus.ring.width') dt('textarea.focus.ring.style') dt('textarea.focus.ring.color');
        outline-offset: dt('textarea.focus.ring.offset');
    }

    .p-textarea.p-invalid {
        border-color: dt('textarea.invalid.border.color');
    }

    .p-textarea.p-variant-filled {
        background: dt('textarea.filled.background');
    }

    .p-textarea.p-variant-filled:enabled:hover {
        background: dt('textarea.filled.hover.background');
    }

    .p-textarea.p-variant-filled:enabled:focus {
        background: dt('textarea.filled.focus.background');
    }

    .p-textarea:disabled {
        opacity: 1;
        background: dt('textarea.disabled.background');
        color: dt('textarea.disabled.color');
    }

    .p-textarea::placeholder {
        color: dt('textarea.placeholder.color');
    }

    .p-textarea.p-invalid::placeholder {
        color: dt('textarea.invalid.placeholder.color');
    }

    .p-textarea-fluid {
        width: 100%;
    }

    .p-textarea-resizable {
        overflow: hidden;
        resize: none;
    }

    .p-textarea-sm {
        font-size: dt('textarea.sm.font.size');
        padding-block: dt('textarea.sm.padding.y');
        padding-inline: dt('textarea.sm.padding.x');
    }

    .p-textarea-lg {
        font-size: dt('textarea.lg.font.size');
        padding-block: dt('textarea.lg.padding.y');
        padding-inline: dt('textarea.lg.padding.x');
    }
`,de={root:function(a){var l=a.instance,i=a.props;return["p-textarea p-component",{"p-filled":l.$filled,"p-textarea-resizable ":i.autoResize,"p-textarea-sm p-inputfield-sm":i.size==="small","p-textarea-lg p-inputfield-lg":i.size==="large","p-invalid":l.$invalid,"p-variant-filled":l.$variant==="filled","p-textarea-fluid":l.$fluid}]}},le=_.extend({name:"textarea",style:se,classes:de}),ue={name:"BaseTextarea",extends:ee,props:{autoResize:Boolean},style:le,provide:function(){return{$pcTextarea:this,$parentInstance:this}}};function S(e){"@babel/helpers - typeof";return S=typeof Symbol=="function"&&typeof Symbol.iterator=="symbol"?function(a){return typeof a}:function(a){return a&&typeof Symbol=="function"&&a.constructor===Symbol&&a!==Symbol.prototype?"symbol":typeof a},S(e)}function ce(e,a,l){return(a=pe(a))in e?Object.defineProperty(e,a,{value:l,enumerable:!0,configurable:!0,writable:!0}):e[a]=l,e}function pe(e){var a=me(e,"string");return S(a)=="symbol"?a:a+""}function me(e,a){if(S(e)!="object"||!e)return e;var l=e[Symbol.toPrimitive];if(l!==void 0){var i=l.call(e,a);if(S(i)!="object")return i;throw new TypeError("@@toPrimitive must return a primitive value.")}return(a==="string"?String:Number)(e)}var A={name:"Textarea",extends:ue,inheritAttrs:!1,observer:null,mounted:function(){var a=this;this.autoResize&&(this.observer=new ResizeObserver(function(){requestAnimationFrame(function(){a.resize()})}),this.observer.observe(this.$el))},updated:function(){this.autoResize&&this.resize()},beforeUnmount:function(){this.observer&&this.observer.disconnect()},methods:{resize:function(){if(this.$el.offsetParent){var a=this.$el.style.height,l=parseInt(a)||0,i=this.$el.scrollHeight,P=!l||i>l,c=l&&i<l;c?(this.$el.style.height="auto",this.$el.style.height="".concat(this.$el.scrollHeight,"px")):P&&(this.$el.style.height="".concat(i,"px"))}},onInput:function(a){this.autoResize&&this.resize(),this.writeValue(a.target.value,a)}},computed:{attrs:function(){return H(this.ptmi("root",{context:{filled:this.$filled,disabled:this.disabled}}),this.formField)},dataP:function(){return te(ce({invalid:this.$invalid,fluid:this.$fluid,filled:this.$variant==="filled"},this.size,this.size))}}},fe=["value","name","disabled","aria-invalid","data-p"];function ve(e,a,l,i,P,c){return x(),w("textarea",H({class:e.cx("root"),value:e.d_value,name:e.name,disabled:e.disabled,"aria-invalid":e.invalid||void 0,"data-p":c.dataP,onInput:a[0]||(a[0]=function(){return c.onInput&&c.onInput.apply(c,arguments)})},c.attrs),null,16,fe)}A.render=ve;const be=[{num:0,name:"Extract"},{num:1,name:"Query"},{num:2,name:"API"},{num:3,name:"Data Assurance"},{num:4,name:"Distribution"},{num:5,name:"Query - view down to practice level"},{num:6,name:"Query - view down to CCG/Borough level"},{num:7,name:"Query - view down to STP level"}],ye=[{num:0,name:"Active"},{num:1,name:"Inactive"}],je=[{num:0,name:"Explicit Consent"},{num:1,name:"Implied Consent"}],ge=[{num:0,name:"Submitted"},{num:1,name:"Approved"}],he=[{num:0,name:"Audit only"},{num:1,name:"Temporary Store And Forward"},{num:2,name:"Permanent Record Store"}],xe=[{num:0,name:"Patient identifiable data"},{num:1,name:"Pseudonymised data"}];function we(e){return e===2||e===4}function Ze(){return ie()}function Se(e){return e?/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(e)?`${e} (legacy user id)`:e:""}async function Pe(e){return(await p.post("/project",e)).data}async function _e(e,a){return(await p.post("/project/updateMappings",{uuid:e,...a})).data}async function et(){return(await p.get("/project")).data}async function tt(e){return(await p.get("/project",{params:{uuid:e}})).data}async function at(e){return(await p.get("/project/publishers",{params:{uuid:e}})).data}async function ot(e){return(await p.get("/project/subscribers",{params:{uuid:e}})).data}async function nt(e){return(await p.get("/project/cohorts",{params:{uuid:e}})).data}async function rt(e){return(await p.get("/project/dataSets",{params:{uuid:e}})).data}async function it(e){return(await p.get("/project/dsas",{params:{uuid:e}})).data}async function st(e){return(await p.get("/project/documents",{params:{uuid:e}})).data}const Ve={class:"project-editor"},Ie={class:"row"},De={class:"dsm-field half"},$e={class:"dsm-field half"},ze={class:"row"},Ce={class:"dsm-field half"},ke={class:"dsm-field half"},Ae={class:"row"},Ne={class:"dsm-field quarter"},Te={class:"dsm-field quarter"},Ue={class:"dsm-field quarter"},Be={class:"dsm-field quarter"},Ee={class:"row"},Oe={class:"dsm-field quarter"},qe={class:"dsm-field quarter"},Me={class:"dsm-field quarter"},Le={key:0,class:"row",style:{"align-items":"center"}},Re={class:"dsm-field",style:{flex:"1 1 auto"}},He={key:0,style:{display:"flex","align-items":"center",gap:"6px","white-space":"nowrap"}},Fe={key:1,class:"row"},Qe={class:"dsm-field half"},Ge={class:"dsm-field half"},Ke=W({__name:"ProjectEditor",props:{editable:{type:Boolean,default:!0},project:{default:null}},emits:["projectSaved"],setup(e,{expose:a,emit:l}){const i=e,P=l,c=ae(),V=k(!1),y=k(!1),o=k({});function D(){var r,t;o.value=i.project?{...i.project}:{name:"",projectStatusId:0,storageProtocolId:0},y.value=!!((r=i.project)!=null&&r.authorisedBy&&((t=i.project)!=null&&t.authorisedDate)),V.value=!1}D(),X(()=>i.project,D);const N=R(()=>we(o.value.projectTypeId)),T=R(()=>!!o.value.startDate&&!!o.value.endDate&&o.value.endDate<o.value.startDate);function F(){o.value.configName&&(o.value.configName=o.value.configName.replace(/\s/g,"_"))}function Q(r){if(!r)return"";const t=new Date(r);return isNaN(t.getTime())?r:t.toLocaleString("en-GB")}function $(r){const t=r==null?void 0:r.trim();return t||void 0}function G(r){var m,f;const t=(m=r==null?void 0:r.response)==null?void 0:m.data;return((f=r==null?void 0:r.response)==null?void 0:f.status)===403?"Only DataSteward admins can edit projects.":typeof t=="string"&&t?t:"The project could not be saved."}async function K(){var m,f,j,g,h,s,U,B,E,O,q,M;V.value=!0;const r=o.value;if(!((m=r.name)!=null&&m.trim())||r.projectStatusId==null)return c.add({severity:"error",summary:"Please enter the required fields marked by *",life:4e3}),!1;if(T.value)return c.add({severity:"error",summary:"End date must come after start date",life:4e3}),!1;const t={uuid:(f=i.project)==null?void 0:f.uuid,name:r.name.trim(),leadUser:(j=i.project)==null?void 0:j.leadUser,technicalLeadUser:(g=i.project)==null?void 0:g.technicalLeadUser,consentModelId:r.consentModelId??void 0,deidentificationLevel:r.deidentificationLevel??void 0,projectTypeId:r.projectTypeId??void 0,securityInfrastructureId:(h=i.project)==null?void 0:h.securityInfrastructureId,ipAddress:(s=i.project)==null?void 0:s.ipAddress,summary:$(r.summary),businessCase:(U=i.project)==null?void 0:U.businessCase,businessCaseStatus:r.businessCaseStatus??void 0,objectives:$(r.objectives),securityArchitectureId:(B=i.project)==null?void 0:B.securityArchitectureId,storageProtocolId:r.storageProtocolId??void 0,flowScheduleId:(E=i.project)==null?void 0:E.flowScheduleId,projectStatusId:r.projectStatusId,startDate:r.startDate||void 0,endDate:r.endDate||void 0,configName:$(r.configName),authorisedBy:y.value?((O=i.project)==null?void 0:O.authorisedBy)||ne.GetUserName()||"current-user":void 0,authorisedDate:y.value?((q=i.project)==null?void 0:q.authorisedDate)||new Date().toISOString().slice(0,19):void 0};try{const I=await Pe(t),z=!((M=i.project)!=null&&M.uuid);return c.add({severity:"success",summary:z?"Project created":"Project saved",life:3e3}),P("projectSaved",z?I:i.project.uuid,z),!0}catch(I){return console.error("Failed to save project",I),c.add({severity:"error",summary:G(I),life:5e3}),!1}}function J(){D()}return a({saveProject:K,cancelEdits:J}),(r,t)=>{var m,f,j,g,h;return x(),w("div",Ve,[n("div",Ie,[n("div",De,[t[13]||(t[13]=n("label",{for:"projectName"},[L("Name "),n("span",{style:{color:"red"}},"*")],-1)),u(d(v),{id:"projectName",modelValue:o.value.name,"onUpdate:modelValue":t[0]||(t[0]=s=>o.value.name=s),disabled:!e.editable,invalid:e.editable&&V.value&&!((m=o.value.name)!=null&&m.trim()),maxlength:"100",style:{width:"100%"}},null,8,["modelValue","disabled","invalid"])]),n("div",$e,[t[14]||(t[14]=n("label",{for:"projectBusinessCase"},"Business case",-1)),u(d(b),{id:"projectBusinessCase",modelValue:o.value.businessCaseStatus,"onUpdate:modelValue":t[1]||(t[1]=s=>o.value.businessCaseStatus=s),options:d(ge),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])])]),n("div",ze,[n("div",Ce,[t[15]||(t[15]=n("label",{for:"projectSummary"},"Summary",-1)),u(d(A),{id:"projectSummary",modelValue:o.value.summary,"onUpdate:modelValue":t[2]||(t[2]=s=>o.value.summary=s),rows:"4",maxlength:"500",disabled:!e.editable,style:{width:"100%",resize:"none"}},null,8,["modelValue","disabled"])]),n("div",ke,[t[16]||(t[16]=n("label",{for:"projectObjectives"},"Objectives",-1)),u(d(A),{id:"projectObjectives",modelValue:o.value.objectives,"onUpdate:modelValue":t[3]||(t[3]=s=>o.value.objectives=s),rows:"4",maxlength:"500",disabled:!e.editable,style:{width:"100%",resize:"none"}},null,8,["modelValue","disabled"])])]),n("div",Ae,[n("div",Ne,[t[17]||(t[17]=n("label",{for:"projectStorageProtocol"},"Storage protocol",-1)),u(d(b),{id:"projectStorageProtocol",modelValue:o.value.storageProtocolId,"onUpdate:modelValue":t[4]||(t[4]=s=>o.value.storageProtocolId=s),options:d(he),"option-value":"num","option-label":"name",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])]),n("div",Te,[t[18]||(t[18]=n("label",{for:"projectConsentModel"},"Patient consent model",-1)),u(d(b),{id:"projectConsentModel",modelValue:o.value.consentModelId,"onUpdate:modelValue":t[5]||(t[5]=s=>o.value.consentModelId=s),options:d(je),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])]),n("div",Ue,[t[19]||(t[19]=n("label",{for:"projectDeidentification"},"De-identification level",-1)),u(d(b),{id:"projectDeidentification",modelValue:o.value.deidentificationLevel,"onUpdate:modelValue":t[6]||(t[6]=s=>o.value.deidentificationLevel=s),options:d(xe),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])]),n("div",Be,[t[20]||(t[20]=n("label",{for:"projectType"},"Project type",-1)),u(d(b),{id:"projectType",modelValue:o.value.projectTypeId,"onUpdate:modelValue":t[7]||(t[7]=s=>o.value.projectTypeId=s),options:d(be),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])])]),n("div",Ee,[n("div",Oe,[t[21]||(t[21]=n("label",{for:"projectStatus"},[L("Status "),n("span",{style:{color:"red"}},"*")],-1)),u(d(b),{id:"projectStatus",modelValue:o.value.projectStatusId,"onUpdate:modelValue":t[8]||(t[8]=s=>o.value.projectStatusId=s),options:d(ye),"option-value":"num","option-label":"name",disabled:!e.editable,invalid:e.editable&&V.value&&o.value.projectStatusId==null,style:{width:"100%"}},null,8,["modelValue","options","disabled","invalid"])]),n("div",qe,[t[22]||(t[22]=n("label",{for:"projectStartDate"},"Start date",-1)),u(d(v),{id:"projectStartDate",modelValue:o.value.startDate,"onUpdate:modelValue":t[9]||(t[9]=s=>o.value.startDate=s),type:"date",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","disabled"])]),n("div",Me,[t[23]||(t[23]=n("label",{for:"projectEndDate"},"End date",-1)),u(d(v),{id:"projectEndDate",modelValue:o.value.endDate,"onUpdate:modelValue":t[10]||(t[10]=s=>o.value.endDate=s),type:"date",disabled:!e.editable,invalid:T.value,style:{width:"100%"}},null,8,["modelValue","disabled","invalid"])]),t[24]||(t[24]=n("div",{class:"quarter"},null,-1))]),N.value||e.editable?(x(),w("div",Le,[Y(n("div",Re,[t[25]||(t[25]=n("label",{for:"projectConfigName"},"Config name",-1)),u(d(v),{id:"projectConfigName",modelValue:o.value.configName,"onUpdate:modelValue":t[11]||(t[11]=s=>o.value.configName=s),maxlength:"200",disabled:!e.editable,style:{width:"100%"},onInput:F},null,8,["modelValue","disabled"])],512),[[Z,N.value]]),e.editable?(x(),w("div",He,[u(d(oe),{modelValue:y.value,"onUpdate:modelValue":t[12]||(t[12]=s=>y.value=s),"input-id":"projectAuthorised",binary:!0},null,8,["modelValue"]),t[26]||(t[26]=n("label",{for:"projectAuthorised"},"authorised?",-1))])):C("",!0)])):C("",!0),(f=e.project)!=null&&f.authorisedBy||(j=e.project)!=null&&j.authorisedDate?(x(),w("div",Fe,[n("div",Qe,[t[27]||(t[27]=n("label",{for:"projectAuthorisedBy"},"Authorised by",-1)),u(d(v),{id:"projectAuthorisedBy","model-value":d(Se)((g=e.project)==null?void 0:g.authorisedBy),disabled:"",style:{width:"100%"}},null,8,["model-value"])]),n("div",Ge,[t[28]||(t[28]=n("label",{for:"projectAuthorisedDate"},"Date authorised",-1)),u(d(v),{id:"projectAuthorisedDate","model-value":Q((h=e.project)==null?void 0:h.authorisedDate),disabled:"",style:{width:"100%"}},null,8,["model-value"])])])):C("",!0)])}}}),dt=re(Ke,[["__scopeId","data-v-f46f02d0"]]);export{dt as P,tt as a,it as b,Ze as c,at as d,ot as e,st as f,et as g,nt as h,rt as i,_e as u};
