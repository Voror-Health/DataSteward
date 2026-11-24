import{m as H,o as g,f as x,A as Q,w as W,h as o,E as L,s as u,D as r,l as X,O as Y,a as k,e as $,U as M}from"./vendor-DN-FZYwn.js";import{B as Z,L as _,A as ee,u as te,t as f,M as ae,N as oe,b as ie}from"./index-DxtGPzFj.js";import{s as v}from"./index-B4-CG65i.js";import{k as de,s as ne,c as le,l as re,p as se,m as ue,n as ce,o as pe,q as me}from"./project.service-B8n3BFlz.js";var fe=`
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
`,ve={root:function(i){var s=i.instance,n=i.props;return["p-textarea p-component",{"p-filled":s.$filled,"p-textarea-resizable ":n.autoResize,"p-textarea-sm p-inputfield-sm":n.size==="small","p-textarea-lg p-inputfield-lg":n.size==="large","p-invalid":s.$invalid,"p-variant-filled":s.$variant==="filled","p-textarea-fluid":s.$fluid}]}},be=Z.extend({name:"textarea",style:fe,classes:ve}),ye={name:"BaseTextarea",extends:_,props:{autoResize:Boolean},style:be,provide:function(){return{$pcTextarea:this,$parentInstance:this}}};function w(t){"@babel/helpers - typeof";return w=typeof Symbol=="function"&&typeof Symbol.iterator=="symbol"?function(i){return typeof i}:function(i){return i&&typeof Symbol=="function"&&i.constructor===Symbol&&i!==Symbol.prototype?"symbol":typeof i},w(t)}function he(t,i,s){return(i=je(i))in t?Object.defineProperty(t,i,{value:s,enumerable:!0,configurable:!0,writable:!0}):t[i]=s,t}function je(t){var i=ge(t,"string");return w(i)=="symbol"?i:i+""}function ge(t,i){if(w(t)!="object"||!t)return t;var s=t[Symbol.toPrimitive];if(s!==void 0){var n=s.call(t,i);if(w(n)!="object")return n;throw new TypeError("@@toPrimitive must return a primitive value.")}return(i==="string"?String:Number)(t)}var N={name:"Textarea",extends:ye,inheritAttrs:!1,observer:null,mounted:function(){var i=this;this.autoResize&&(this.observer=new ResizeObserver(function(){requestAnimationFrame(function(){i.resize()})}),this.observer.observe(this.$el))},updated:function(){this.autoResize&&this.resize()},beforeUnmount:function(){this.observer&&this.observer.disconnect()},methods:{resize:function(){if(this.$el.offsetParent){var i=this.$el.style.height,s=parseInt(i)||0,n=this.$el.scrollHeight,S=!s||n>s,c=s&&n<s;c?(this.$el.style.height="auto",this.$el.style.height="".concat(this.$el.scrollHeight,"px")):S&&(this.$el.style.height="".concat(n,"px"))}},onInput:function(i){this.autoResize&&this.resize(),this.writeValue(i.target.value,i)}},computed:{attrs:function(){return H(this.ptmi("root",{context:{filled:this.$filled,disabled:this.disabled}}),this.formField)},dataP:function(){return ee(he({invalid:this.$invalid,fluid:this.$fluid,filled:this.$variant==="filled"},this.size,this.size))}}},xe=["value","name","disabled","aria-invalid","data-p"];function we(t,i,s,n,S,c){return g(),x("textarea",H({class:t.cx("root"),value:t.d_value,name:t.name,disabled:t.disabled,"aria-invalid":t.invalid||void 0,"data-p":c.dataP,onInput:i[0]||(i[0]=function(){return c.onInput&&c.onInput.apply(c,arguments)})},c.attrs),null,16,xe)}N.render=we;const Se={class:"project-editor"},Ve={class:"row"},Ie={class:"dsm-field half"},De={class:"dsm-field half"},Pe={class:"row"},ze={class:"dsm-field half"},ke={class:"dsm-field half"},$e={class:"row"},Ne={class:"dsm-field quarter"},Ue={class:"dsm-field quarter"},Be={class:"dsm-field quarter"},Te={class:"dsm-field quarter"},Ce={class:"row"},Ae={class:"dsm-field quarter"},Oe={class:"dsm-field quarter"},qe={class:"dsm-field quarter"},Ee={key:0,class:"row",style:{"align-items":"center"}},Le={class:"dsm-field",style:{flex:"1 1 auto"}},Me={key:0,style:{display:"flex","align-items":"center",gap:"6px","white-space":"nowrap"}},He={key:1,class:"row"},Re={class:"dsm-field half"},Fe={class:"dsm-field half"},Ge=Q({__name:"ProjectEditor",props:{editable:{type:Boolean,default:!0},project:{default:null}},emits:["projectSaved"],setup(t,{expose:i,emit:s}){const n=t,S=s,c=te(),V=$(!1),b=$(!1),a=$({});function D(){var d,e;a.value=n.project?{...n.project}:{name:"",projectStatusId:0,storageProtocolId:0},b.value=!!((d=n.project)!=null&&d.authorisedBy&&((e=n.project)!=null&&e.authorisedDate)),V.value=!1}D(),W(()=>n.project,D);const U=M(()=>me(a.value.projectTypeId)),B=M(()=>!!a.value.startDate&&!!a.value.endDate&&a.value.endDate<a.value.startDate);function R(){a.value.configName&&(a.value.configName=a.value.configName.replace(/\s/g,"_"))}function F(d){if(!d)return"";const e=new Date(d);return isNaN(e.getTime())?d:e.toLocaleString("en-GB")}function P(d){const e=d==null?void 0:d.trim();return e||void 0}function G(d){var p,m;const e=(p=d==null?void 0:d.response)==null?void 0:p.data;return((m=d==null?void 0:d.response)==null?void 0:m.status)===403?"Only DataSteward admins can edit projects.":typeof e=="string"&&e?e:"The project could not be saved."}async function K(){var p,m,y,h,j,l,T,C,A,O,q,E;V.value=!0;const d=a.value;if(!((p=d.name)!=null&&p.trim())||d.projectStatusId==null)return c.add({severity:"error",summary:"Please enter the required fields marked by *",life:4e3}),!1;if(B.value)return c.add({severity:"error",summary:"End date must come after start date",life:4e3}),!1;const e={uuid:(m=n.project)==null?void 0:m.uuid,name:d.name.trim(),leadUser:(y=n.project)==null?void 0:y.leadUser,technicalLeadUser:(h=n.project)==null?void 0:h.technicalLeadUser,consentModelId:d.consentModelId??void 0,deidentificationLevel:d.deidentificationLevel??void 0,projectTypeId:d.projectTypeId??void 0,securityInfrastructureId:(j=n.project)==null?void 0:j.securityInfrastructureId,ipAddress:(l=n.project)==null?void 0:l.ipAddress,summary:P(d.summary),businessCase:(T=n.project)==null?void 0:T.businessCase,businessCaseStatus:d.businessCaseStatus??void 0,objectives:P(d.objectives),securityArchitectureId:(C=n.project)==null?void 0:C.securityArchitectureId,storageProtocolId:d.storageProtocolId??void 0,flowScheduleId:(A=n.project)==null?void 0:A.flowScheduleId,projectStatusId:d.projectStatusId,startDate:d.startDate||void 0,endDate:d.endDate||void 0,configName:P(d.configName),authorisedBy:b.value?((O=n.project)==null?void 0:O.authorisedBy)||oe.GetUserName()||"current-user":void 0,authorisedDate:b.value?((q=n.project)==null?void 0:q.authorisedDate)||new Date().toISOString().slice(0,19):void 0};try{const I=await pe(e),z=!((E=n.project)!=null&&E.uuid);return c.add({severity:"success",summary:z?"Project created":"Project saved",life:3e3}),S("projectSaved",z?I:n.project.uuid,z),!0}catch(I){return console.error("Failed to save project",I),c.add({severity:"error",summary:G(I),life:5e3}),!1}}function J(){D()}return i({saveProject:K,cancelEdits:J}),(d,e)=>{var p,m,y,h,j;return g(),x("div",Se,[o("div",Ve,[o("div",Ie,[e[13]||(e[13]=o("label",{for:"projectName"},[L("Name "),o("span",{style:{color:"red"}},"*")],-1)),u(r(f),{id:"projectName",modelValue:a.value.name,"onUpdate:modelValue":e[0]||(e[0]=l=>a.value.name=l),disabled:!t.editable,invalid:t.editable&&V.value&&!((p=a.value.name)!=null&&p.trim()),maxlength:"100",style:{width:"100%"}},null,8,["modelValue","disabled","invalid"])]),o("div",De,[e[14]||(e[14]=o("label",{for:"projectBusinessCase"},"Business case",-1)),u(r(v),{id:"projectBusinessCase",modelValue:a.value.businessCaseStatus,"onUpdate:modelValue":e[1]||(e[1]=l=>a.value.businessCaseStatus=l),options:r(de),"option-value":"num","option-label":"name","show-clear":"",disabled:!t.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])])]),o("div",Pe,[o("div",ze,[e[15]||(e[15]=o("label",{for:"projectSummary"},"Summary",-1)),u(r(N),{id:"projectSummary",modelValue:a.value.summary,"onUpdate:modelValue":e[2]||(e[2]=l=>a.value.summary=l),rows:"4",maxlength:"500",disabled:!t.editable,style:{width:"100%",resize:"none"}},null,8,["modelValue","disabled"])]),o("div",ke,[e[16]||(e[16]=o("label",{for:"projectObjectives"},"Objectives",-1)),u(r(N),{id:"projectObjectives",modelValue:a.value.objectives,"onUpdate:modelValue":e[3]||(e[3]=l=>a.value.objectives=l),rows:"4",maxlength:"500",disabled:!t.editable,style:{width:"100%",resize:"none"}},null,8,["modelValue","disabled"])])]),o("div",$e,[o("div",Ne,[e[17]||(e[17]=o("label",{for:"projectStorageProtocol"},"Storage protocol",-1)),u(r(v),{id:"projectStorageProtocol",modelValue:a.value.storageProtocolId,"onUpdate:modelValue":e[4]||(e[4]=l=>a.value.storageProtocolId=l),options:r(ne),"option-value":"num","option-label":"name",disabled:!t.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])]),o("div",Ue,[e[18]||(e[18]=o("label",{for:"projectConsentModel"},"Patient consent model",-1)),u(r(v),{id:"projectConsentModel",modelValue:a.value.consentModelId,"onUpdate:modelValue":e[5]||(e[5]=l=>a.value.consentModelId=l),options:r(le),"option-value":"num","option-label":"name","show-clear":"",disabled:!t.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])]),o("div",Be,[e[19]||(e[19]=o("label",{for:"projectDeidentification"},"De-identification level",-1)),u(r(v),{id:"projectDeidentification",modelValue:a.value.deidentificationLevel,"onUpdate:modelValue":e[6]||(e[6]=l=>a.value.deidentificationLevel=l),options:r(re),"option-value":"num","option-label":"name","show-clear":"",disabled:!t.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])]),o("div",Te,[e[20]||(e[20]=o("label",{for:"projectType"},"Project type",-1)),u(r(v),{id:"projectType",modelValue:a.value.projectTypeId,"onUpdate:modelValue":e[7]||(e[7]=l=>a.value.projectTypeId=l),options:r(se),"option-value":"num","option-label":"name","show-clear":"",disabled:!t.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"])])]),o("div",Ce,[o("div",Ae,[e[21]||(e[21]=o("label",{for:"projectStatus"},[L("Status "),o("span",{style:{color:"red"}},"*")],-1)),u(r(v),{id:"projectStatus",modelValue:a.value.projectStatusId,"onUpdate:modelValue":e[8]||(e[8]=l=>a.value.projectStatusId=l),options:r(ue),"option-value":"num","option-label":"name",disabled:!t.editable,invalid:t.editable&&V.value&&a.value.projectStatusId==null,style:{width:"100%"}},null,8,["modelValue","options","disabled","invalid"])]),o("div",Oe,[e[22]||(e[22]=o("label",{for:"projectStartDate"},"Start date",-1)),u(r(f),{id:"projectStartDate",modelValue:a.value.startDate,"onUpdate:modelValue":e[9]||(e[9]=l=>a.value.startDate=l),type:"date",disabled:!t.editable,style:{width:"100%"}},null,8,["modelValue","disabled"])]),o("div",qe,[e[23]||(e[23]=o("label",{for:"projectEndDate"},"End date",-1)),u(r(f),{id:"projectEndDate",modelValue:a.value.endDate,"onUpdate:modelValue":e[10]||(e[10]=l=>a.value.endDate=l),type:"date",disabled:!t.editable,invalid:B.value,style:{width:"100%"}},null,8,["modelValue","disabled","invalid"])]),e[24]||(e[24]=o("div",{class:"quarter"},null,-1))]),U.value||t.editable?(g(),x("div",Ee,[X(o("div",Le,[e[25]||(e[25]=o("label",{for:"projectConfigName"},"Config name",-1)),u(r(f),{id:"projectConfigName",modelValue:a.value.configName,"onUpdate:modelValue":e[11]||(e[11]=l=>a.value.configName=l),maxlength:"200",disabled:!t.editable,style:{width:"100%"},onInput:R},null,8,["modelValue","disabled"])],512),[[Y,U.value]]),t.editable?(g(),x("div",Me,[u(r(ae),{modelValue:b.value,"onUpdate:modelValue":e[12]||(e[12]=l=>b.value=l),"input-id":"projectAuthorised",binary:!0},null,8,["modelValue"]),e[26]||(e[26]=o("label",{for:"projectAuthorised"},"authorised?",-1))])):k("",!0)])):k("",!0),(m=t.project)!=null&&m.authorisedBy||(y=t.project)!=null&&y.authorisedDate?(g(),x("div",He,[o("div",Re,[e[27]||(e[27]=o("label",{for:"projectAuthorisedBy"},"Authorised by",-1)),u(r(f),{id:"projectAuthorisedBy","model-value":r(ce)((h=t.project)==null?void 0:h.authorisedBy),disabled:"",style:{width:"100%"}},null,8,["model-value"])]),o("div",Fe,[e[28]||(e[28]=o("label",{for:"projectAuthorisedDate"},"Date authorised",-1)),u(r(f),{id:"projectAuthorisedDate","model-value":F((j=t.project)==null?void 0:j.authorisedDate),disabled:"",style:{width:"100%"}},null,8,["model-value"])])])):k("",!0)])}}}),Xe=ie(Ge,[["__scopeId","data-v-f46f02d0"]]);export{Xe as P};
